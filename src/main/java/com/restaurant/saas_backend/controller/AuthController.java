package com.restaurant.saas_backend.controller;

import com.restaurant.saas_backend.config.ErrorResponse;
import com.restaurant.saas_backend.dto.*;
import com.restaurant.saas_backend.model.Restaurant;
import com.restaurant.saas_backend.model.Role;
import com.restaurant.saas_backend.model.User;
import com.restaurant.saas_backend.repository.RestaurantRepository;
import com.restaurant.saas_backend.security.jwt.TokenProvider;
import com.restaurant.saas_backend.service.UserService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private static final Logger log = LoggerFactory.getLogger(AuthController.class);

    private final UserService userService;
    private final TokenProvider tokenProvider;
    private final RestaurantRepository restaurantRepository;

    public AuthController(UserService userService, TokenProvider tokenProvider, RestaurantRepository restaurantRepository) {
        this.userService = userService;
        this.tokenProvider = tokenProvider;
        this.restaurantRepository = restaurantRepository;
    }

    // ============================================
    // LOGIN ENDPOINT
    // ============================================
    @PostMapping("/login")
    public ResponseEntity<?> login(@RequestBody LoginRequest loginRequest) {
        try {
            if (loginRequest == null || loginRequest.getEmail() == null || loginRequest.getEmail().isBlank() ||
                    loginRequest.getPassword() == null || loginRequest.getPassword().isBlank()) {
                return ResponseEntity.badRequest()
                        .body(new ErrorResponse("Email and password are required"));
            }

            User user = userService.authenticate(
                    loginRequest.getRestaurantId(),
                    loginRequest.getEmail(),
                    loginRequest.getPassword()
            );

            if (user == null) {
                return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                        .body(new ErrorResponse("Invalid email or password"));
            }

            String token = tokenProvider.createToken(user);
            LoginResponse response = buildLoginResponse(token, user);

            return ResponseEntity.ok(response);

        } catch (Exception ex) {
            log.error("Authentication failed for email: {}", loginRequest != null ? loginRequest.getEmail() : "null", ex);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(new ErrorResponse("Login failed: " + ex.getMessage()));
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

            // Validate token and extract user email or ID
            // Note: TokenProvider allows parsing even if expired depending on configuration,
            // or you can extract claims safely. Here we validate and extract the username/email.
            if (!tokenProvider.validateToken(oldToken)) {
                return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                        .body(new ErrorResponse("Token is completely invalid or expired beyond refresh window"));
            }

            String email = tokenProvider.getUsernameFromToken(oldToken);
            User user = userService.getUserByEmail(email);

            if (user == null) {
                return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                        .body(new ErrorResponse("User no longer exists"));
            }

            // Issue a fresh token
            String newToken = tokenProvider.createToken(user);
            LoginResponse response = buildLoginResponse(newToken, user);

            return ResponseEntity.ok(response);

        } catch (Exception ex) {
            log.error("Token refresh failed", ex);
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(new ErrorResponse("Token refresh failed: " + ex.getMessage()));
        }
    }

    private LoginResponse buildLoginResponse(String token, User user) {
        LoginResponse response = new LoginResponse();
        response.setToken(token);
        response.setTokenType("Bearer");
        response.setUserId(user.getId());
        response.setEmail(user.getEmail());
        response.setFirstName(user.getFirstName());
        response.setLastName(user.getLastName());
        response.setRole(user.getRole());

        if (user.getRestaurant() != null) {
            response.setRestaurantId(user.getRestaurant().getId());
            response.setRestaurantSlug(user.getRestaurant().getSlug());
        }
        return response;
    }

    // ============================================
    // REGISTER ENDPOINT
    // ============================================
    @PostMapping("/register")
    public ResponseEntity<?> register(@RequestBody RegisterRequest registerRequest) {
        try {
            if (registerRequest == null ||
                    registerRequest.getRestaurantId() == null ||
                    registerRequest.getEmail() == null || registerRequest.getEmail().isBlank() ||
                    registerRequest.getPassword() == null || registerRequest.getPassword().isBlank()) {
                return ResponseEntity.badRequest()
                        .body(new ErrorResponse("Restaurant ID, email, and password are required"));
            }

            if (userService.existsByEmail(registerRequest.getEmail())) {
                return ResponseEntity.status(HttpStatus.CONFLICT)
                        .body(new ErrorResponse("User with this email already exists"));
            }

            Restaurant restaurant = restaurantRepository.findById(registerRequest.getRestaurantId())
                    .orElseThrow(() -> new RuntimeException("Restaurant not found with ID: " + registerRequest.getRestaurantId()));

            User user = buildUserEntity(registerRequest, restaurant);
            User savedUser = userService.createUser(user);

            RegisterResponse response = new RegisterResponse();
            response.setUserId(savedUser.getId());
            response.setEmail(savedUser.getEmail());
            response.setFirstName(savedUser.getFirstName());
            response.setLastName(savedUser.getLastName());
            response.setMessage("User registered successfully");

            return ResponseEntity.status(HttpStatus.CREATED).body(response);

        } catch (Exception ex) {
            log.error("Registration failed for request: {}", registerRequest, ex);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(new ErrorResponse("Registration failed: " + ex.getMessage()));
        }
    }

    private User buildUserEntity(RegisterRequest registerRequest, Restaurant restaurant) {
        User user = new User();
        user.setRestaurant(restaurant);
        user.setEmail(registerRequest.getEmail().trim().toLowerCase());
        user.setPasswordHash(registerRequest.getPassword());
        user.setFirstName(registerRequest.getFirstName() != null ? registerRequest.getFirstName().trim() : null);
        user.setLastName(registerRequest.getLastName() != null ? registerRequest.getLastName().trim() : null);
        user.setPhone(registerRequest.getPhone() != null ? registerRequest.getPhone().trim() : null);
        user.setRole(Role.ROLE_CUSTOMER);
        return user;
    }
}