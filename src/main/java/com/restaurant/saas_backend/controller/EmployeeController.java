package com.restaurant.saas_backend.controller;

import com.restaurant.saas_backend.dto.CreateEmployeeRequest;
import com.restaurant.saas_backend.model.User;
import com.restaurant.saas_backend.service.UserService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/employees")
public class EmployeeController {

    private final UserService userService;

    public EmployeeController(UserService userService) {
        this.userService = userService;
    }

    /**
     * Store Owner/Admin endpoint to onboard new staff.
     * The tenant ID is resolved automatically from the manager's JWT.
     */
    @PostMapping
    @PreAuthorize("hasAnyRole('RESTAURANT_ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<User> createEmployee(@Valid @RequestBody CreateEmployeeRequest request) {
        User createdStaff = userService.createEmployeeForCurrentTenant(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(createdStaff);
    }
}
