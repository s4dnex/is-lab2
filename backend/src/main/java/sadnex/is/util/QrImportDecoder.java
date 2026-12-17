package sadnex.is.util;

import com.google.zxing.BinaryBitmap;
import com.google.zxing.ChecksumException;
import com.google.zxing.DecodeHintType;
import com.google.zxing.FormatException;
import com.google.zxing.NotFoundException;
import com.google.zxing.client.j2se.BufferedImageLuminanceSource;
import com.google.zxing.common.HybridBinarizer;
import com.google.zxing.qrcode.QRCodeReader;
import org.springframework.stereotype.Component;
import sadnex.is.exception.ImportFileException;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.zip.InflaterInputStream;

@Component
public class QrImportDecoder {
    private static final int MAX_JSON_BYTES = 1024 * 1024;
    private static final int MAX_IMAGE_SIDE = 4096;

    private static final Map<DecodeHintType, Object> HINTS = Map.of(
            DecodeHintType.PURE_BARCODE, Boolean.TRUE,
            DecodeHintType.CHARACTER_SET, StandardCharsets.ISO_8859_1.name()
    );

    public byte[] decode(byte[] png) {
        return inflate(readQrCode(readPng(png)));
    }

    private static BufferedImage readPng(byte[] png) {
        ImageReader reader = ImageIO.getImageReadersByFormatName("png").next();
        try (ImageInputStream input = ImageIO.createImageInputStream(new ByteArrayInputStream(png))) {
            reader.setInput(input);
            if (Math.max(reader.getWidth(0), reader.getHeight(0)) <= MAX_IMAGE_SIDE) {
                return reader.read(0);
            }
        } catch (IOException | RuntimeException e) {
            throw new ImportFileException("The file is not a PNG image or is damaged");
        } finally {
            reader.dispose();
        }
        throw new ImportFileException("The image is too large: at most "
                + MAX_IMAGE_SIDE + "×" + MAX_IMAGE_SIDE + " pixels are allowed");
    }

    private static byte[] readQrCode(BufferedImage image) {
        BinaryBitmap bitmap = new BinaryBitmap(new HybridBinarizer(new BufferedImageLuminanceSource(image)));
        try {
            return new QRCodeReader().decode(bitmap, HINTS).getText().getBytes(StandardCharsets.ISO_8859_1);
        } catch (NotFoundException e) {
            throw new ImportFileException("No QR code was found: the image must hold a QR code and nothing else");
        } catch (ChecksumException | FormatException e) {
            throw new ImportFileException("The QR code in the image is damaged and cannot be read");
        }
    }

    private static byte[] inflate(byte[] data) {
        byte[] json;
        try (InputStream input = new InflaterInputStream(new ByteArrayInputStream(data))) {
            json = input.readNBytes(MAX_JSON_BYTES + 1);
        } catch (IOException e) {
            throw new ImportFileException("The data in the QR code cannot be decompressed: Deflate in the zlib format is expected");
        }
        if (json.length > MAX_JSON_BYTES) {
            throw new ImportFileException("The decompressed data is too large: at most "
                    + MAX_JSON_BYTES / 1024 + " KiB are allowed");
        }
        return json;
    }
}
