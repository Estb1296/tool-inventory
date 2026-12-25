package com.restaurant.saas_backend.JUnitTests.service;

import com.restaurant.saas_backend.config.GlobalExceptionHandler;
import com.restaurant.saas_backend.controller.AdminCatalogController;
import com.restaurant.saas_backend.dto.LocationResponse;
import com.restaurant.saas_backend.exception.ConflictException;
import com.restaurant.saas_backend.exception.DuplicateResourceException;
import com.restaurant.saas_backend.exception.ResourceNotFoundException;
import com.restaurant.saas_backend.security.JwtAuthenticationEntryPoint;
import com.restaurant.saas_backend.security.jwt.JWTFilter;
import com.restaurant.saas_backend.service.CatalogService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = AdminCatalogController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import(GlobalExceptionHandler.class)
class AdminCatalogControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private CatalogService catalogService;

    @MockBean
    private JWTFilter jwtAuthenticationFilter;

    @MockBean
    private JwtAuthenticationEntryPoint jwtAuthenticationEntryPoint;

    @Test
    void getLocation_returns200() throws Exception {
        LocationResponse resp = new LocationResponse(
                11L, "F-01", UUID.randomUUID(), "F", "Shelf F-01", true
        );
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
}