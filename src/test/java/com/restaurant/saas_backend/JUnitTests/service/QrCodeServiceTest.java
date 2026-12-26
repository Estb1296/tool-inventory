package com.restaurant.saas_backend.JUnitTests.service;

import com.google.zxing.BinaryBitmap;
import com.google.zxing.client.j2se.BufferedImageLuminanceSource;
import com.google.zxing.common.HybridBinarizer;
import com.google.zxing.qrcode.QRCodeReader;
import com.restaurant.saas_backend.service.QrCodeService;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class QrCodeServiceTest {

    private final QrCodeService service = new QrCodeService();
    private final UUID token = UUID.randomUUID();

    private BufferedImage decodeImage(byte[] png) throws Exception {
        BufferedImage image = ImageIO.read(new ByteArrayInputStream(png));
        assertNotNull(image, "bytes must be a readable PNG image");
        return image;
    }

    @Test
    void png_startsWithPngSignature() {
        byte[] png = service.png(token, 300);

        assertEquals((byte) 0x89, png[0]);
        assertEquals((byte) 'P', png[1]);
        assertEquals((byte) 'N', png[2]);
        assertEquals((byte) 'G', png[3]);
    }

    @Test
    void png_roundTripDecodesToSameToken() throws Exception {
        BufferedImage image = decodeImage(service.png(token, 400));
        BinaryBitmap bitmap = new BinaryBitmap(new HybridBinarizer(new BufferedImageLuminanceSource(image)));

        String decoded = new QRCodeReader().decode(bitmap).getText();

        assertEquals(token.toString(), decoded);
    }

    @Test
    void png_usesRequestedSize() throws Exception {
        BufferedImage image = decodeImage(service.png(token, 256));

        assertEquals(256, image.getWidth());
        assertEquals(256, image.getHeight());
    }

    @Test
    void png_clampsTooSmallSizeUpTo128() throws Exception {
        assertEquals(128, decodeImage(service.png(token, 10)).getWidth());
    }

    @Test
    void png_clampsTooLargeSizeDownTo1024() throws Exception {
        assertEquals(1024, decodeImage(service.png(token, 5000)).getWidth());
    }
}