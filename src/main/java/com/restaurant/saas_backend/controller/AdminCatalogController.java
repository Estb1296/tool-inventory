package com.restaurant.saas_backend.controller;

import com.restaurant.saas_backend.dto.*;
import com.restaurant.saas_backend.model.Tool;
import com.restaurant.saas_backend.service.CatalogService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/admin")
@PreAuthorize("hasRole('ADMIN')")
public class AdminCatalogController {

    private final CatalogService catalogService;

    public AdminCatalogController(CatalogService catalogService) {
        this.catalogService = catalogService;
    }

    @GetMapping("/locations")
    public List<LocationResponse> listLocations() { return catalogService.listLocations(); }

    @GetMapping("/locations/{id:\\d+}")
    public LocationResponse getLocation(@PathVariable Long id) { return catalogService.getLocation(id); }

    @PostMapping("/locations")
    public ResponseEntity<LocationResponse> createLocation(@Valid @RequestBody LocationRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(catalogService.createLocation(request));
    }

    @PutMapping("/locations/{id:\\d+}")
    public LocationResponse updateLocation(@PathVariable Long id, @Valid @RequestBody LocationRequest request) {
        return catalogService.updateLocation(id, request);
    }

    @PostMapping("/locations/{id:\\d+}/deactivate")
    public LocationResponse deactivateLocation(@PathVariable Long id) { return catalogService.setLocationActive(id, false); }

    @PostMapping("/locations/{id:\\d+}/activate")
    public LocationResponse activateLocation(@PathVariable Long id) { return catalogService.setLocationActive(id, true); }

    @GetMapping("/tools")
    public List<ToolResponse> listTools(@RequestParam(required = false) Tool.Status status) {
        return catalogService.listTools(status);
    }

    @GetMapping("/tools/{id:\\d+}")
    public ToolResponse getTool(@PathVariable Long id) { return catalogService.getTool(id); }

    @PostMapping("/tools")
    public ResponseEntity<ToolResponse> createTool(@Valid @RequestBody ToolRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(catalogService.createTool(request));
    }

    @PutMapping("/tools/{id:\\d+}")
    public ToolResponse updateTool(@PathVariable Long id, @Valid @RequestBody ToolRequest request) {
        return catalogService.updateTool(id, request);
    }

    @PostMapping("/tools/{id:\\d+}/status")
    public ToolResponse changeStatus(@PathVariable Long id, @Valid @RequestBody ToolStatusRequest request) {
        return catalogService.changeStatus(id, request.status());
    }
}
