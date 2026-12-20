package com.restaurant.saas_backend.controller;

import com.restaurant.saas_backend.dto.CreateEmployeeRequest;
import com.restaurant.saas_backend.dto.UpdateUserRequest;
import com.restaurant.saas_backend.dto.UserResponse;
import com.restaurant.saas_backend.exception.InvalidInputException;
import com.restaurant.saas_backend.exception.ResourceNotFoundException;
import com.restaurant.saas_backend.model.User;
import com.restaurant.saas_backend.service.UserService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * Admin-only endpoints for managing user accounts: list, view, create employees and admins,
 * update, and deactivate or reactivate.
 * <p>
 * There is no public registration. Every account is created here by an admin. The whole
 * class requires {@code ROLE_ADMIN}.
 */
@RestController
@RequestMapping("/api/v1/admin/users")
@PreAuthorize("hasRole('ADMIN')")
public class AdminUserController {

    private final UserService userService;

    public AdminUserController(UserService userService) {
        this.userService = userService;
    }

    /**
     * Lists every user account.
     *
     * @return all users as {@link UserResponse} objects (the password hash is never included)
     */
    @GetMapping
    public List<UserResponse> getAllUsers() {
        return userService.getAllUsers().stream().map(UserResponse::from).toList();
    }

    /**
     * Checks whether an employee number is already in use before creating an account
     * or importing records. Kept on a distinct prefix from {@code /employees} so future
     * sub-routes under {@code /employees/**} never collide.
     *
     * @param employeeNumber the employee number to check
     * @return {@code 200 OK} with {@code {"exists": true|false}}
     */
    @GetMapping("/employee-numbers/exists")
    public ResponseEntity<Map<String, Boolean>> employeeExists(@RequestParam String employeeNumber) {
        boolean exists = userService.existsByEmployeeNumber(employeeNumber);
        return ResponseEntity.ok(Map.of("exists", exists));
    }

    /**
     * Fetches one user by internal ID.
     *
     * @param userId the internal ID of the user
     * @return the user as a {@link UserResponse}
     * @throws ResourceNotFoundException if no user has this ID
     */
    @GetMapping("/{userId:\\d+}")
    public UserResponse getUserById(@PathVariable Long userId) {
        return UserResponse.from(userService.getUserById(userId));
    }

    /**
     * Adds a regular employee account.
     * <p>
     * The role is always {@code ROLE_EMPLOYEE}, so the client cannot choose it. The employee
     * number is required and permanent. The badge number and email are optional. The password
     * must be at least 8 characters and is hashed before it is saved.
     *
     * @param request the new employee's details (employee number, names, password, and
     *                optional badge, email and phone)
     * @return {@code 201 Created} with the new account as a {@link UserResponse}
     * @throws InvalidInputException if a required field is missing or invalid, or if the
     *                               employee number, badge or email is already in use
     */
    @PostMapping("/employees")
    public ResponseEntity<UserResponse> createEmployee(@RequestBody CreateEmployeeRequest request) {
        User created = userService.createEmployee(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(UserResponse.from(created));
    }

    /**
     * Adds another admin account (for example, a second person who maintains the system).
     * <p>
     * Same fields and rules as {@link #createEmployee}, except the role is
     * {@code ROLE_ADMIN} and an email address is required, because admins receive 2FA codes
     * and password resets there. Only an existing admin can call this.
     *
     * @param request the new admin's details; the email must be provided
     * @return {@code 201 Created} with the new account as a {@link UserResponse}
     * @throws InvalidInputException if a required field (including email) is missing or
     *                               invalid, or if the employee number, badge or email is
     *                               already in use
     */
    @PostMapping("/admins")
    public ResponseEntity<UserResponse> createAdmin(@RequestBody CreateEmployeeRequest request) {
        User created = userService.createAdmin(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(UserResponse.from(created));
    }

    /**
     * Updates an existing user. This is a PATCH, so only the fields that are sent are
     * changed and any field left out stays as it was.
     * <p>
     * Allowed changes: first name, last name, phone, badge number (for a lost or reissued
     * badge), email, and password (a reset). Not allowed here: employee number (it matches
     * Epicor/HR), role, and active status.
     *
     * @param userId  the internal ID of the user to update
     * @param request the fields to change; a null field means "leave unchanged"
     * @return the updated account as a {@link UserResponse}
     * @throws ResourceNotFoundException if no user has this ID
     * @throws InvalidInputException     if the body is missing, a value is invalid, or the
     *                                   new badge or email already belongs to someone else
     */
    @PatchMapping("/{userId:\\d+}")
    public UserResponse updateUser(
            @PathVariable Long userId,
            @RequestBody(required = false) UpdateUserRequest request
    ) {
        if (request == null) {
            throw new InvalidInputException("Update request body is required");
        }

        User changes = new User();
        changes.setId(userId);
        changes.setFirstName(request.getFirstName());
        changes.setLastName(request.getLastName());
        changes.setPhone(request.getPhone());
        changes.setBadgeNumber(request.getBadgeNumber());
        changes.setEmail(request.getEmail());
        changes.setPasswordHash(request.getPassword()); // raw; hashed in the service
        return UserResponse.from(userService.updateUser(changes));
    }

    /**
     * Deactivates an account so the person can no longer log in or refresh a token.
     * <p>
     * The user is never deleted, so past check-outs stay in the history. An admin cannot
     * deactivate their own account, which prevents locking everyone out. The check compares
     * the target's employee number with the logged-in username.
     *
     * @param userId         the internal ID of the user to deactivate
     * @param authentication the currently logged-in admin, supplied by Spring Security
     * @return {@code 204 No Content} on success
     * @throws ResourceNotFoundException if no user has this ID
     * @throws InvalidInputException     if the admin tries to deactivate themselves
     */
    @PostMapping("/{userId:\\d+}/deactivate")
    public ResponseEntity<Void> deactivateUser(@PathVariable Long userId, Authentication authentication) {
        User target = userService.getUserById(userId);
        if (authentication != null && target.getEmployeeNumber().equals(authentication.getName())) {
            throw new InvalidInputException("You cannot deactivate your own account");
        }
        userService.deactivateUser(userId);
        return ResponseEntity.noContent().build();
    }

    /**
     * Reactivates a previously deactivated account, so the person can log in again.
     *
     * @param userId the internal ID of the user to reactivate
     * @return {@code 204 No Content} on success
     * @throws ResourceNotFoundException if no user has this ID
     */
    @PostMapping("/{userId:\\d+}/reactivate")
    public ResponseEntity<Void> reactivateUser(@PathVariable Long userId) {
        userService.reactivateUser(userId);
        return ResponseEntity.noContent().build();
    }
}