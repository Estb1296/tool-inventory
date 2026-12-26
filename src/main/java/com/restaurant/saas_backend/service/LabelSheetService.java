package com.restaurant.saas_backend.service;

import com.restaurant.saas_backend.dto.LocationResponse;
import com.restaurant.saas_backend.dto.ToolResponse;
import com.restaurant.saas_backend.exception.InvalidInputException;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDFont;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.List;
import java.util.UUID;

/** Builds printable label sheets (24 per US Letter page) containing a QR code and short text. */
@Service
public class LabelSheetService {

    private static final int COLS = 3;
    private static final int ROWS = 8;
    private static final int MAX_LABELS = 500;

    private static final float LABEL_W = 180f;   // 2.5 in
    private static final float LABEL_H = 90f;    // 1.25 in
    private static final float PAGE_W = PDRectangle.LETTER.getWidth();
    private static final float PAGE_H = PDRectangle.LETTER.getHeight();
    private static final float MARGIN_X = (PAGE_W - COLS * LABEL_W) / 2;
    private static final float MARGIN_Y = (PAGE_H - ROWS * LABEL_H) / 2;
    private static final float PAD = 9f;
    private static final float QR_SIZE = LABEL_H - 2 * PAD;

    private final QrCodeService qrCodeService;

    public LabelSheetService(QrCodeService qrCodeService) {
        this.qrCodeService = qrCodeService;
    }

    private record Label(UUID qrToken, String title, int titleSize, String line2, String line3) {}

    /** One label per tool: asset tag, name and home shelf. */
    public byte[] toolLabels(List<ToolResponse> tools) {
        return render(tools.stream()
                .map(t -> new Label(t.qrToken(), t.assetTag(), 14, t.name(), "Home: " + t.homeLocationCode()))
                .toList());
    }

    /** One label per shelf: code, zone and description. */
    public byte[] shelfLabels(List<LocationResponse> shelves) {
        return render(shelves.stream()
                .map(s -> new Label(s.qrToken(), s.code(), 20,
                        s.zone() == null ? "" : "Zone " + s.zone(),
                        s.description() == null ? "" : s.description()))
                .toList());
    }

    private byte[] render(List<Label> labels) {
        if (labels.isEmpty()) {
            throw new InvalidInputException("No labels to print");
        }
        if (labels.size() > MAX_LABELS) {
            throw new InvalidInputException("Too many labels in one sheet (max " + MAX_LABELS + ")");
        }
        try (PDDocument doc = new PDDocument(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            PDFont bold = new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD);
            PDFont regular = new PDType1Font(Standard14Fonts.FontName.HELVETICA);
            int perPage = COLS * ROWS;

            for (int start = 0; start < labels.size(); start += perPage) {
                PDPage page = new PDPage(PDRectangle.LETTER);
                doc.addPage(page);
                try (PDPageContentStream cs = new PDPageContentStream(doc, page)) {
                    for (int i = 0; i < perPage && start + i < labels.size(); i++) {
                        drawLabel(doc, cs, labels.get(start + i), i % COLS, i / COLS, bold, regular);
                    }
                }
            }
            doc.save(out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new IllegalStateException("Label sheet generation failed", e);
        }
    }

    private void drawLabel(PDDocument doc, PDPageContentStream cs, Label label,
                           int col, int row, PDFont bold, PDFont regular) throws IOException {
        float x = MARGIN_X + col * LABEL_W;
        float top = PAGE_H - MARGIN_Y - row * LABEL_H;

        // light cut line
        cs.setStrokingColor(0.8f);
        cs.addRect(x, top - LABEL_H, LABEL_W, LABEL_H);
        cs.stroke();
        cs.setStrokingColor(0f);

        PDImageXObject qr = PDImageXObject.createFromByteArray(doc, qrCodeService.png(label.qrToken(), 300), "qr");
        cs.drawImage(qr, x + PAD, top - PAD - QR_SIZE, QR_SIZE, QR_SIZE);

        float textX = x + PAD + QR_SIZE + 8f;
        float maxW = LABEL_W - (textX - x) - PAD;
        text(cs, bold, label.titleSize(), textX, top - 28f, label.title(), maxW);
        text(cs, regular, 9f, textX, top - 46f, label.line2(), maxW);
        text(cs, regular, 9f, textX, top - 60f, label.line3(), maxW);
    }

    private void text(PDPageContentStream cs, PDFont font, float size, float x, float y,
                      String raw, float maxWidth) throws IOException {
        String s = fit(font, size, raw, maxWidth);
        if (s.isEmpty()) {
            return;
        }
        cs.beginText();
        cs.setFont(font, size);
        cs.newLineAtOffset(x, y);
        cs.showText(s);
        cs.endText();
    }

    /** Keeps only printable ASCII (the built-in PDF fonts cannot draw anything else) and trims to fit. */
    private String fit(PDFont font, float size, String raw, float maxWidth) throws IOException {
        String s = raw == null ? "" : raw.replaceAll("[^\\x20-\\x7E]", "?").trim();
        while (!s.isEmpty() && font.getStringWidth(s) / 1000f * size > maxWidth) {
            s = s.substring(0, s.length() - 1);
        }
        return s;
    }
}