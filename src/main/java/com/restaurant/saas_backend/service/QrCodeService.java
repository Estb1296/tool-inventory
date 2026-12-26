package com.restaurant.saas_backend.service;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.WriterException;
import com.google.zxing.client.j2se.MatrixToImageWriter;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Map;
import java.util.UUID;

/** Renders a QR code PNG that contains only a random token, never tool or company data. */
@Service
public class QrCodeService {

    private static final int MIN_SIZE = 128;
    private static final int MAX_SIZE = 1024;

    /**
     * @param token the tool or shelf QR token to encode
     * @param size  width and height in pixels (clamped to 128-1024)
     * @return PNG image bytes
     */
    public byte[] png(UUID token, int size) {
        int px = Math.clamp(size, MIN_SIZE, MAX_SIZE);
        // Level Q survives scuffs and smudges on a shop-floor label.
        Map<EncodeHintType, Object> hints = Map.of(
                EncodeHintType.ERROR_CORRECTION, ErrorCorrectionLevel.Q,
                EncodeHintType.MARGIN, 2);
        try {
            BitMatrix matrix = new QRCodeWriter()
                    .encode(token.toString(), BarcodeFormat.QR_CODE, px, px, hints);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            MatrixToImageWriter.writeToStream(matrix, "PNG", out);
            return out.toByteArray();
        } catch (WriterException | IOException e) {
            throw new IllegalStateException("QR generation failed", e);
        }
    }
}