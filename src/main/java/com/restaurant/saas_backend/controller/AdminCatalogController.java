package com.restaurant.saas_backend.controller;

import com.restaurant.saas_backend.dto.*;
import com.restaurant.saas_backend.model.Tool;
import com.restaurant.saas_backend.service.CatalogService;
import com.restaurant.saas_backend.service.LabelSheetService;
import com.restaurant.saas_backend.service.QrCodeService;
import jakarta.validation.Valid;
import org.springframework.http.*;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/admin")
@PreAuthorize("hasRole('ADMIN')")
public class AdminCatalogController {

    private final CatalogService catalogService;
    private final QrCodeService qrCodeService;
    private final LabelSheetService labelSheetService;

    public AdminCatalogController(CatalogService catalogService, QrCodeService qrCodeService,
                                  LabelSheetService labelSheetService) {
        this.catalogService = catalogService;
        this.qrCodeService = qrCodeService;
        this.labelSheetService = labelSheetService;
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
    /** QR label image for a tool. */
    @GetMapping(value = "/tools/{id:\\d+}/qr.png", produces = MediaType.IMAGE_PNG_VALUE)
    public ResponseEntity<byte[]> toolQr(@PathVariable Long id,
                                         @RequestParam(defaultValue = "300") int size) {
        byte[] png = qrCodeService.png(catalogService.getTool(id).qrToken(), size);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .contentType(MediaType.IMAGE_PNG).body(png);
    }

    /** QR label image for a shelf. */
    @GetMapping(value = "/locations/{id:\\d+}/qr.png", produces = MediaType.IMAGE_PNG_VALUE)
    public ResponseEntity<byte[]> locationQr(@PathVariable Long id,
                                             @RequestParam(defaultValue = "300") int size) {
        byte[] png = qrCodeService.png(catalogService.getLocation(id).qrToken(), size);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .contentType(MediaType.IMAGE_PNG).body(png);
    }
    /** Printable tool label sheet. Optional ?ids=1,2,3; with no ids it prints every tool that is not retired. */
    @GetMapping(value = "/tools/labels.pdf", produces = MediaType.APPLICATION_PDF_VALUE)
    public ResponseEntity<byte[]> toolLabels(@RequestParam(required = false) List<Long> ids) {
        boolean all = ids == null || ids.isEmpty();
        List<ToolResponse> tools = catalogService.listTools(null).stream()
                .filter(t -> all ? t.status() != Tool.Status.RETIRED : ids.contains(t.id()))
                .toList();
        return pdf(labelSheetService.toolLabels(tools), "tool-labels.pdf");
    }

    /** Printable shelf label sheet. Optional ?ids=1,2,3; with no ids it prints every active shelf. */
    @GetMapping(value = "/locations/labels.pdf", produces = MediaType.APPLICATION_PDF_VALUE)
    public ResponseEntity<byte[]> shelfLabels(@RequestParam(required = false) List<Long> ids) {
        boolean all = ids == null || ids.isEmpty();
        List<LocationResponse> shelves = catalogService.listLocations().stream()
                .filter(s -> all ? s.active() : ids.contains(s.id()))
                .toList();
        return pdf(labelSheetService.shelfLabels(shelves), "shelf-labels.pdf");
    }

    private ResponseEntity<byte[]> pdf(byte[] bytes, String filename) {
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"" + filename + "\"")
                .contentType(MediaType.APPLICATION_PDF)
                .body(bytes);
    }
}
