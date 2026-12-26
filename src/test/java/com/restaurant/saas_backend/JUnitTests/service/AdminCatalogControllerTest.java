package com.restaurant.saas_backend.JUnitTests.service;

import com.restaurant.saas_backend.config.GlobalExceptionHandler;
import com.restaurant.saas_backend.controller.AdminCatalogController;
import com.restaurant.saas_backend.dto.LocationResponse;
import com.restaurant.saas_backend.dto.ToolResponse;
import com.restaurant.saas_backend.exception.ConflictException;
import com.restaurant.saas_backend.exception.DuplicateResourceException;
import com.restaurant.saas_backend.exception.ResourceNotFoundException;
import com.restaurant.saas_backend.model.Tool;
import com.restaurant.saas_backend.security.JwtAuthenticationEntryPoint;
import com.restaurant.saas_backend.security.jwt.JWTFilter;
import com.restaurant.saas_backend.service.CatalogService;
import com.restaurant.saas_backend.service.LabelSheetService;
import com.restaurant.saas_backend.service.QrCodeService;
import lombok.Getter;
import lombok.Setter;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = AdminCatalogController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import(GlobalExceptionHandler.class)
class AdminCatalogControllerTest {

    private static final UUID QR_TOKEN = UUID.fromString("3f2a9c10-7b44-4d2e-9a11-5c8e0d6b1f77");
    private static final byte[] FAKE_PNG = {(byte) 0x89, 'P', 'N', 'G'};
    private static final byte[] FAKE_PDF = "%PDF-1.4\n".getBytes();

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private CatalogService catalogService;

    @MockBean
    private QrCodeService qrCodeService;

    @MockBean
    private LabelSheetService labelSheetService;

    @Setter
    @Getter
    @MockBean
    private JWTFilter jwtAuthenticationFilter;

    @Setter
    @Getter
    @MockBean
    private JwtAuthenticationEntryPoint jwtAuthenticationEntryPoint;

    private ToolResponse toolResponse(Long id, String code, Tool.Status status) {
        return new ToolResponse(
                id,
                code,
                QR_TOKEN,
                "Torque Wrench #" + id,
                "Hand tool",
                "SN-10000" + id,
                null,
                "A-01",
                "A-01",
                status,
                null,
                null
        );
    }

    private LocationResponse locationResponse(Long id, String code, boolean active) {
        return new LocationResponse(id, code, QR_TOKEN, "F", "Shelf " + code, active);
    }

    // ---------- existing catalog tests ----------

    @Test
    void getLocation_returns200() throws Exception {
        LocationResponse resp = locationResponse(11L, "F-01", true);
        when(catalogService.getLocation(11L)).thenReturn(resp);

        mockMvc.perform(get("/api/v1/admin/locations/11"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("F-01"));
    }

    @Test
    void getTool_missing_returns404WithMatchingBodyStatus() throws Exception {
        when(catalogService.getTool(999L))
                .thenThrow(new ResourceNotFoundException("Tool not found: 999"));

        mockMvc.perform(get("/api/v1/admin/tools/999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.errorCode").value("NOT_FOUND"));
    }

    @Test
    void createLocation_duplicate_returns409WithMatchingBodyStatus() throws Exception {
        when(catalogService.createLocation(any()))
                .thenThrow(new DuplicateResourceException("Location code already exists: F-01"));

        mockMvc.perform(post("/api/v1/admin/locations")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"F-01\",\"zone\":\"F\",\"description\":\"Dup\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.errorCode").value("DUPLICATE_RESOURCE"));
    }

    @Test
    void setLocationActive_guardConflict_returns409() throws Exception {
        when(catalogService.setLocationActive(eq(11L), eq(false)))
                .thenThrow(new ConflictException("Move or retire the tools whose home is this shelf first"));

        mockMvc.perform(post("/api/v1/admin/locations/11/deactivate"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.errorCode").value("CONFLICT"));
    }

    // ---------- QR endpoints ----------

    @Test
    void toolQr_returnsPngWithNoStore() throws Exception {
        when(catalogService.getTool(1L)).thenReturn(toolResponse(1L, "T-0001", Tool.Status.AVAILABLE));
        when(qrCodeService.png(QR_TOKEN, 300)).thenReturn(FAKE_PNG);

        mockMvc.perform(get("/api/v1/admin/tools/1/qr.png"))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.IMAGE_PNG))
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
                .andExpect(content().bytes(FAKE_PNG));
    }

    @Test
    void toolQr_passesRequestedSizeToService() throws Exception {
        when(catalogService.getTool(1L)).thenReturn(toolResponse(1L, "T-0001", Tool.Status.AVAILABLE));
        when(qrCodeService.png(QR_TOKEN, 512)).thenReturn(FAKE_PNG);

        mockMvc.perform(get("/api/v1/admin/tools/1/qr.png").param("size", "512"))
                .andExpect(status().isOk());

        verify(qrCodeService).png(QR_TOKEN, 512);
    }

    @Test
    void toolQr_missingTool_returns404() throws Exception {
        when(catalogService.getTool(999L))
                .thenThrow(new ResourceNotFoundException("Tool not found: 999"));

        mockMvc.perform(get("/api/v1/admin/tools/999/qr.png"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errorCode").value("NOT_FOUND"));
    }

    @Test
    void locationQr_returnsPngWithNoStore() throws Exception {
        when(catalogService.getLocation(11L)).thenReturn(locationResponse(11L, "F-01", true));
        when(qrCodeService.png(QR_TOKEN, 300)).thenReturn(FAKE_PNG);

        mockMvc.perform(get("/api/v1/admin/locations/11/qr.png"))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.IMAGE_PNG))
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
                .andExpect(content().bytes(FAKE_PNG));
    }

    @Test
    void locationQr_passesRequestedSizeToService() throws Exception {
        when(catalogService.getLocation(11L)).thenReturn(locationResponse(11L, "F-01", true));
        when(qrCodeService.png(QR_TOKEN, 600)).thenReturn(FAKE_PNG);

        mockMvc.perform(get("/api/v1/admin/locations/11/qr.png").param("size", "600"))
                .andExpect(status().isOk());

        verify(qrCodeService).png(QR_TOKEN, 600);
    }

    @Test
    void locationQr_missingShelf_returns404() throws Exception {
        when(catalogService.getLocation(999L))
                .thenThrow(new ResourceNotFoundException("Location not found: 999"));

        mockMvc.perform(get("/api/v1/admin/locations/999/qr.png"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errorCode").value("NOT_FOUND"));
    }

    // ---------- printable PDF label sheet endpoints ----------

    @Test
    void toolLabels_withoutIds_excludesRetiredToolsAndReturnsPdf() throws Exception {
        ToolResponse active = toolResponse(1L, "T-0001", Tool.Status.AVAILABLE);
        ToolResponse checkedOut = toolResponse(2L, "T-0002", Tool.Status.CHECKED_OUT);
        ToolResponse retired = toolResponse(3L, "T-0003", Tool.Status.RETIRED);

        when(catalogService.listTools(null)).thenReturn(List.of(active, checkedOut, retired));
        when(labelSheetService.toolLabels(List.of(active, checkedOut))).thenReturn(FAKE_PDF);

        mockMvc.perform(get("/api/v1/admin/tools/labels.pdf"))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_PDF))
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"tool-labels.pdf\""))
                .andExpect(content().bytes(FAKE_PDF));

        verify(labelSheetService).toolLabels(argThat(list ->
                list.size() == 2 && list.stream().noneMatch(t -> t.status() == Tool.Status.RETIRED)));
    }

    @Test
    void toolLabels_withIds_filtersToRequestedIdsEvenIfRetired() throws Exception {
        ToolResponse t1 = toolResponse(1L, "T-0001", Tool.Status.AVAILABLE);
        ToolResponse t2 = toolResponse(2L, "T-0002", Tool.Status.RETIRED);
        ToolResponse t3 = toolResponse(3L, "T-0003", Tool.Status.AVAILABLE);

        when(catalogService.listTools(null)).thenReturn(List.of(t1, t2, t3));
        when(labelSheetService.toolLabels(List.of(t1, t2))).thenReturn(FAKE_PDF);

        mockMvc.perform(get("/api/v1/admin/tools/labels.pdf").param("ids", "1,2"))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_PDF))
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"tool-labels.pdf\""))
                .andExpect(content().bytes(FAKE_PDF));

        verify(labelSheetService).toolLabels(List.of(t1, t2));
    }

    @Test
    void shelfLabels_withoutIds_excludesInactiveShelvesAndReturnsPdf() throws Exception {
        LocationResponse activeShelf = locationResponse(11L, "F-01", true);
        LocationResponse inactiveShelf = locationResponse(12L, "F-02", false);

        when(catalogService.listLocations()).thenReturn(List.of(activeShelf, inactiveShelf));
        when(labelSheetService.shelfLabels(List.of(activeShelf))).thenReturn(FAKE_PDF);

        mockMvc.perform(get("/api/v1/admin/locations/labels.pdf"))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_PDF))
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"shelf-labels.pdf\""))
                .andExpect(content().bytes(FAKE_PDF));

        verify(labelSheetService).shelfLabels(List.of(activeShelf));
    }

    @Test
    void shelfLabels_withIds_filtersToRequestedIdsEvenIfInactive() throws Exception {
        LocationResponse s1 = locationResponse(11L, "F-01", true);
        LocationResponse s2 = locationResponse(12L, "F-02", false);
        LocationResponse s3 = locationResponse(13L, "F-03", true);

        when(catalogService.listLocations()).thenReturn(List.of(s1, s2, s3));
        when(labelSheetService.shelfLabels(List.of(s2, s3))).thenReturn(FAKE_PDF);

        mockMvc.perform(get("/api/v1/admin/locations/labels.pdf").param("ids", "12,13"))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_PDF))
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"shelf-labels.pdf\""))
                .andExpect(content().bytes(FAKE_PDF));

        verify(labelSheetService).shelfLabels(List.of(s2, s3));
    }
}