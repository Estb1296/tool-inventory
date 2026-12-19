package com.restaurant.saas_backend.controller;

import com.restaurant.saas_backend.config.ErrorResponse;
import com.restaurant.saas_backend.model.User;
import com.restaurant.saas_backend.security.SecurityUtils;
import com.restaurant.saas_backend.service.UserService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/customers/me")
public class CustomerUserController {

    private final UserService userService;

    public CustomerUserController(UserService userService) {
        this.userService = userService;
    }

    /**
     * Get profile of the currently logged-in customer.
     */
    @GetMapping
    @PreAuthorize("hasRole('CUSTOMER')")
    public ResponseEntity<?> getMyProfile() {
        try {
            String currentEmail = SecurityUtils.getCurrentUsername()
                    .orElseThrow(() -> new IllegalStateException("No authenticated user found"));

            User currentUser = userService.getUserByEmail(currentEmail);

            return ResponseEntity.ok(currentUser);
        } catch (Exception ex) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(new ErrorResponse("Unable to fetch profile: " + ex.getMessage()));
        }
    }

    /**
     * Update details for the currently logged-in customer.
     **/

     @PutMapping
     @PreAuthorize("hasRole('CUSTOMER')")
     public ResponseEntity<?> updateMyProfile(@RequestBody User profileUpdates) {
     try {
     // 1. Fetch the authenticated user's email from JWT
     String currentEmail = SecurityUtils.getCurrentUsername()
     .orElseThrow(() -> new IllegalStateException("No authenticated user found"));

     // 2. Load the authenticated user using currentEmail (resolves the warning & prevents IDOR)
     User existingUser = userService.getUserByEmail(currentEmail);

     // 3. Update permitted profile fields safely
     existingUser.setFirstName(profileUpdates.getFirstName());
     existingUser.setLastName(profileUpdates.getLastName());
     existingUser.setPhone(profileUpdates.getPhone());

     User updatedUser = userService.updateUser(existingUser);
     return ResponseEntity.ok(updatedUser);
     } catch (Exception ex) {
     return ResponseEntity.status(HttpStatus.BAD_REQUEST)
     .body(new ErrorResponse("Failed to update profile: " + ex.getMessage()));
     }
     }
}
