package com.restaurant.saas_backend.JUnitTests.service;

import com.restaurant.saas_backend.dto.LocationResponse;
import com.restaurant.saas_backend.dto.ToolResponse;
import com.restaurant.saas_backend.exception.InvalidInputException;
import com.restaurant.saas_backend.model.Tool;
import com.restaurant.saas_backend.service.LabelSheetService;
import com.restaurant.saas_backend.service.QrCodeService;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.List;
import java.util.UUID;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class LabelSheetServiceTest {

    @Mock
    private QrCodeService qrCodeService;

    private LabelSheetService labelSheetService;
    private byte[] validPng;

    @BeforeEach
    void setUp() throws IOException {
        labelSheetService = new LabelSheetService(qrCodeService);

        // Minimal valid 1x1 PNG so PDFBox's PDImageXObject.createFromByteArray succeeds
        BufferedImage img = new BufferedImage(1, 1, BufferedImage.TYPE_INT_RGB);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(img, "png", out);
        validPng = out.toByteArray();
    }

    private ToolResponse sampleTool(long id, String assetTag, String name, String homeCode, UUID qrToken) {
        return new ToolResponse(
                id,
                assetTag,
                qrToken,
                name,
                "Hand tool",
                "SN-" + id,
                null,
                homeCode,
                homeCode,
                Tool.Status.AVAILABLE,
                null,
                null
        );
    }

    private LocationResponse sampleShelf(long id, String code, String zone, String description, UUID qrToken) {
        return new LocationResponse(id, code, qrToken, zone, description, true);
    }

    @Test
    @DisplayName("toolLabels generates a 1-page PDF containing asset tag, name, home shelf, and QR code")
    void toolLabels_singlePage_containsExpectedText() throws IOException {
        UUID token = UUID.fromString("3f2a9c10-7b44-4d2e-9a11-5c8e0d6b1f77");
        when(qrCodeService.png(token, 300)).thenReturn(validPng);

        byte[] pdf = labelSheetService.toolLabels(List.of(
                sampleTool(1L, "T-0001", "Torque Wrench", "A-01", token)
        ));

        assertNotNull(pdf);
        assertTrue(pdf.length > 0);
        verify(qrCodeService, times(1)).png(token, 300);

        try (PDDocument doc = Loader.loadPDF(pdf)) {
            assertEquals(1, doc.getNumberOfPages());
            String text = new PDFTextStripper().getText(doc);
            assertTrue(text.contains("T-0001"));
            assertTrue(text.contains("Torque Wrench"));
            assertTrue(text.contains("Home: A-01"));
        }
    }

    @Test
    @DisplayName("toolLabels replaces non-ASCII characters with '?' for built-in PDF fonts")
    void toolLabels_sanitizesNonAsciiCharacters() throws IOException {
        UUID token = UUID.randomUUID();
        when(qrCodeService.png(token, 300)).thenReturn(validPng);

        byte[] pdf = labelSheetService.toolLabels(List.of(
                sampleTool(1L, "T-0002", "Wrench — 10mm", "B-02", token)
        ));

        try (PDDocument doc = Loader.loadPDF(pdf)) {
            String text = new PDFTextStripper().getText(doc);
            assertTrue(text.contains("Wrench ? 10mm"));
        }
    }

    @Test
    @DisplayName("shelfLabels handles null zone and description cleanly")
    void shelfLabels_handlesNullZoneAndDescription() throws IOException {
        UUID token = UUID.randomUUID();
        when(qrCodeService.png(token, 300)).thenReturn(validPng);

        byte[] pdf = labelSheetService.shelfLabels(List.of(
                sampleShelf(11L, "F-01", null, null, token)
        ));

        try (PDDocument doc = Loader.loadPDF(pdf)) {
            assertEquals(1, doc.getNumberOfPages());
            String text = new PDFTextStripper().getText(doc);
            assertTrue(text.contains("F-01"));
            assertFalse(text.contains("Zone "));
        }
    }

    @Test
    @DisplayName("shelfLabels renders code, zone prefix, and description")
    void shelfLabels_containsExpectedText() throws IOException {
        UUID token = UUID.randomUUID();
        when(qrCodeService.png(token, 300)).thenReturn(validPng);

        byte[] pdf = labelSheetService.shelfLabels(List.of(
                sampleShelf(12L, "C-04", "C", "Metric sockets", token)
        ));

        try (PDDocument doc = Loader.loadPDF(pdf)) {
            String text = new PDFTextStripper().getText(doc);
            assertTrue(text.contains("C-04"));
            assertTrue(text.contains("Zone C"));
            assertTrue(text.contains("Metric sockets"));
        }
    }

    @Test
    @DisplayName("render paginates at 24 labels per US Letter page")
    void toolLabels_paginatesAt24PerPage() throws IOException {
        when(qrCodeService.png(any(UUID.class), eq(300))).thenReturn(validPng);

        List<ToolResponse> tools = IntStream.rangeClosed(1, 25)
                .mapToObj(i -> sampleTool(i, "T-" + i, "Tool " + i, "A-01", UUID.randomUUID()))
                .toList();

        byte[] pdf = labelSheetService.toolLabels(tools);

        try (PDDocument doc = Loader.loadPDF(pdf)) {
            assertEquals(2, doc.getNumberOfPages());
        }
        verify(qrCodeService, times(25)).png(any(UUID.class), eq(300));
    }

    @Test
    @DisplayName("toolLabels throws InvalidInputException when list is empty")
    void toolLabels_emptyList_throwsInvalidInputException() {
        InvalidInputException ex = assertThrows(
                InvalidInputException.class,
                () -> labelSheetService.toolLabels(List.of())
        );
        assertEquals("No labels to print", ex.getMessage());
        verifyNoInteractions(qrCodeService);
    }

    @Test
    @DisplayName("shelfLabels throws InvalidInputException when list is empty")
    void shelfLabels_emptyList_throwsInvalidInputException() {
        InvalidInputException ex = assertThrows(
                InvalidInputException.class,
                () -> labelSheetService.shelfLabels(List.of())
        );
        assertEquals("No labels to print", ex.getMessage());
        verifyNoInteractions(qrCodeService);
    }

    @Test
    @DisplayName("toolLabels throws InvalidInputException when label count exceeds MAX_LABELS (500)")
    void toolLabels_overMaxLimit_throwsInvalidInputException() {
        List<ToolResponse> tooMany = IntStream.rangeClosed(1, 501)
                .mapToObj(i -> sampleTool(i, "T-" + i, "Tool " + i, "A-01", UUID.randomUUID()))
                .toList();

        InvalidInputException ex = assertThrows(
                InvalidInputException.class,
                () -> labelSheetService.toolLabels(tooMany)
        );
        assertEquals("Too many labels in one sheet (max 500)", ex.getMessage());
        verifyNoInteractions(qrCodeService);
    }
}