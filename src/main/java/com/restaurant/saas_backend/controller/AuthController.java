package com.restaurant.saas_backend.controller;

import com.restaurant.saas_backend.config.ErrorResponse;
import com.restaurant.saas_backend.dto.*;
import com.restaurant.saas_backend.exception.InvalidInputException;
import com.restaurant.saas_backend.exception.ResourceNotFoundException;
import com.restaurant.saas_backend.model.MfaChallenge;
import com.restaurant.saas_backend.model.User;
import com.restaurant.saas_backend.security.jwt.TokenProvider;
import com.restaurant.saas_backend.service.MfaChallengeService;
import com.restaurant.saas_backend.service.UserService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private static final Logger log = LoggerFactory.getLogger(AuthController.class);

    private final UserService userService;
    private final TokenProvider tokenProvider;
    private final MfaChallengeService mfaChallengeService;

    public AuthController(UserService userService, TokenProvider tokenProvider,
                          MfaChallengeService mfaChallengeService) {
        this.userService = userService;
        this.tokenProvider = tokenProvider;
        this.mfaChallengeService = mfaChallengeService;
    }

    // ============================================
    // LOGIN ENDPOINT
    // ============================================
    @PostMapping("/login")
    public ResponseEntity<?> login(@RequestBody LoginRequest loginRequest) {
        boolean hasEmployeeNumber = loginRequest != null
                && loginRequest.getEmployeeNumber() != null && !loginRequest.getEmployeeNumber().isBlank();
        boolean hasBadge = loginRequest != null
                && loginRequest.getBadgeNumber() != null && !loginRequest.getBadgeNumber().isBlank();

        if (loginRequest == null
                || loginRequest.getPassword() == null || loginRequest.getPassword().isBlank()
                || hasEmployeeNumber == hasBadge) {
            return ResponseEntity.badRequest()
                    .body(new ErrorResponse("Provide a password and either an employee number or a badge number"));
        }

        String identifier = hasEmployeeNumber ? loginRequest.getEmployeeNumber() : loginRequest.getBadgeNumber();

        try {
            User candidate = hasEmployeeNumber
                    ? userService.findActiveByEmployeeNumberOrNull(loginRequest.getEmployeeNumber())
                    : userService.findActiveByBadgeOrNull(loginRequest.getBadgeNumber());

            if (candidate == null) {
                log.warn("Failed login attempt for identifier: {}", identifier);
                return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                        .body(new ErrorResponse("Invalid credentials"));
            }

            Instant now = Instant.now();
            if (candidate.isAccountLocked(now)) {
                log.warn("Locked account login attempt for employeeNumber: {}", candidate.getEmployeeNumber());
                return ResponseEntity.status(HttpStatus.LOCKED)
                        .body(new ErrorResponse("Account is temporarily locked due to failed login attempts"));
            }

            if (!userService.verifyPassword(loginRequest.getPassword(), candidate.getPasswordHash())) {
                userService.recordFailedLogin(candidate.getId());
                log.warn("Failed password attempt for employeeNumber: {}", candidate.getEmployeeNumber());
                return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                        .body(new ErrorResponse("Invalid credentials"));
            }

            // If MFA is required for this account, issue a challenge instead of a JWT.
            // Clear failed attempts after MFA verification succeeds (or immediately if no MFA).
            if (mfaChallengeService.isMfaRequired(candidate)) {
                MfaChallenge.Channel channel = mfaChallengeService.resolveChannel(candidate);
                MfaChallenge challenge = mfaChallengeService.createAndSend(candidate, channel);
                String masked = mfaChallengeService.maskDestination(candidate, channel);
                return ResponseEntity.status(HttpStatus.ACCEPTED)
                        .body(MfaChallengeResponse.from(challenge, masked));
            }

            userService.clearLoginFailures(candidate.getId());
            String token = tokenProvider.createToken(candidate, false, false);
            return ResponseEntity.ok(buildLoginResponse(token, candidate));

        } catch (Exception ex) {
            log.error("Login error for identifier: {}", identifier, ex);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(new ErrorResponse("Login failed. Please try again."));
        }
    }

    // ============================================
    // TOKEN REFRESH ENDPOINT
    // ============================================
    @PostMapping("/refresh")
    public ResponseEntity<?> refreshToken(@RequestHeader("Authorization") String authHeader) {
        try {
            if (authHeader == null || !authHeader.startsWith("Bearer ")) {
                return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                        .body(new ErrorResponse("Missing or invalid Authorization header"));
            }

            String oldToken = authHeader.substring(7);

            if (!tokenProvider.validateToken(oldToken)) {
                return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                        .body(new ErrorResponse("Token is invalid or expired"));
            }

            String employeeNumber = tokenProvider.getUsernameFromToken(oldToken);

            User user;
            try {
                user = userService.getUserByEmployeeNumber(employeeNumber);
            } catch (ResourceNotFoundException e) {
                return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                        .body(new ErrorResponse("User no longer exists"));
            }

            if (!user.isActivated()) {
                return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                        .body(new ErrorResponse("Account is deactivated"));
            }

            if (user.isAccountLocked(Instant.now())) {
                return ResponseEntity.status(HttpStatus.LOCKED)
                        .body(new ErrorResponse("Account is temporarily locked"));
            }

            String newToken = tokenProvider.createToken(user);
            return ResponseEntity.ok(buildLoginResponse(newToken, user));

        } catch (Exception ex) {
            log.error("Token refresh failed", ex);
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(new ErrorResponse("Token refresh failed"));
        }
    }

    private LoginResponse buildLoginResponse(String token, User user) {
        LoginResponse response = new LoginResponse();
        response.setToken(token);
        response.setTokenType("Bearer");
        response.setUserId(user.getId());
        response.setEmployeeNumber(user.getEmployeeNumber());
        response.setFirstName(user.getFirstName());
        response.setLastName(user.getLastName());
        response.setRole(user.getRole());
        return response;
    }

    @PostMapping("/mfa/verify")
    public ResponseEntity<?> verifyMfa(@RequestBody MfaVerifyRequest request) {
        if (request == null || isBlank(request.getChallengeId()) || isBlank(request.getCode())) {
            return ResponseEntity.badRequest()
                    .body(new ErrorResponse("challengeId and code are required"));
        }

        try {
            User user = mfaChallengeService.verifyAndConsume(request.getChallengeId(), request.getCode());
            if (!user.isActivated()) {
                return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                        .body(new ErrorResponse("Account is deactivated"));
            }
            if (user.isAccountLocked(Instant.now())) {
                return ResponseEntity.status(HttpStatus.LOCKED)
                        .body(new ErrorResponse("Account is temporarily locked"));
            }

            userService.clearLoginFailures(user.getId());
            String token = tokenProvider.createToken(user, false, true);
            return ResponseEntity.ok(buildLoginResponse(token, user));
        } catch (InvalidInputException ex) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(new ErrorResponse(ex.getMessage()));
        }
    }

    @PostMapping("/mfa/resend")
    public ResponseEntity<?> resendMfa(@RequestBody MfaResendRequest request) {
        if (request == null || isBlank(request.getChallengeId())) {
            return ResponseEntity.badRequest()
                    .body(new ErrorResponse("challengeId is required"));
        }

        try {
            MfaChallenge updated = mfaChallengeService.resend(request.getChallengeId());
            return ResponseEntity.ok(MfaChallengeResponse.from(
                    updated,
                    mfaChallengeService.maskDestination(updated.getUser(), updated.getChannel())
            ));
        } catch (InvalidInputException ex) {
            return ResponseEntity.badRequest()
                    .body(new ErrorResponse(ex.getMessage()));
        }
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}