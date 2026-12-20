package com.restaurant.saas_backend.controller;

import com.restaurant.saas_backend.dto.ToolCheckInRequest;
import com.restaurant.saas_backend.dto.ToolCheckOutRequest;
import com.restaurant.saas_backend.dto.ToolScanResponse;
import com.restaurant.saas_backend.exception.InvalidInputException;
import com.restaurant.saas_backend.service.ToolScanService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/tools/scan")
@PreAuthorize("hasAnyRole('EMPLOYEE', 'ADMIN')")
public class ToolScanController {

    private final ToolScanService toolScanService;

    public ToolScanController(ToolScanService toolScanService) {
        this.toolScanService = toolScanService;
    }

    @PostMapping("/check-out")
    public ResponseEntity<ToolScanResponse> checkOut(
            Authentication authentication,
            @Valid @RequestBody ToolCheckOutRequest request
    ) {
        String actorEmployeeNumber = requireActor(authentication);
        ToolScanResponse response = toolScanService.checkOut(actorEmployeeNumber, request);
        return ResponseEntity.ok(response);
    }

    @PostMapping("/check-in")
    public ResponseEntity<ToolScanResponse> checkIn(
            Authentication authentication,
            @Valid @RequestBody ToolCheckInRequest request
    ) {
        String actorEmployeeNumber = requireActor(authentication);
        ToolScanResponse response = toolScanService.checkIn(actorEmployeeNumber, request);
        return ResponseEntity.ok(response);
    }

    private String requireActor(Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated()
                || authentication.getName() == null || authentication.getName().isBlank()) {
            throw new InvalidInputException("Authenticated employee principal is missing");
        }
        return authentication.getName();
    }
}