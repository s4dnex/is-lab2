package sadnex.is.util;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.BinaryBitmap;
import com.google.zxing.ChecksumException;
import com.google.zxing.DecodeHintType;
import com.google.zxing.EncodeHintType;
import com.google.zxing.FormatException;
import com.google.zxing.NotFoundException;
import com.google.zxing.Result;
import com.google.zxing.ResultMetadataType;
import com.google.zxing.WriterException;
import com.google.zxing.client.j2se.BufferedImageLuminanceSource;
import com.google.zxing.client.j2se.MatrixToImageWriter;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.common.GlobalHistogramBinarizer;
import com.google.zxing.common.HybridBinarizer;
import com.google.zxing.qrcode.QRCodeReader;
import com.google.zxing.qrcode.QRCodeWriter;
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel;
import org.springframework.stereotype.Component;
import sadnex.is.exception.ImportFileException;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.zip.DataFormatException;
import java.util.zip.Deflater;
import java.util.zip.Inflater;

@Component
public class QrImportCodec {
    static final int MAX_INFLATED_BYTES = 1024 * 1024;
    static final int MAX_IMAGE_SIDE = 4096;

    private static final byte[] PNG_SIGNATURE = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n'};

    public byte[] decode(byte[] png) {
        BufferedImage image = readPng(png);
        return inflate(readQrCode(image));
    }

    public byte[] encode(byte[] json, int moduleSize) {
        byte[] compressed = deflate(json);
        String contents = new String(compressed, StandardCharsets.ISO_8859_1);
        Map<EncodeHintType, Object> hints = Map.of(
                EncodeHintType.CHARACTER_SET, StandardCharsets.ISO_8859_1.name(),
                EncodeHintType.ERROR_CORRECTION, ErrorCorrectionLevel.L,
                EncodeHintType.MARGIN, 4);
        try {
            BitMatrix modules = new QRCodeWriter().encode(contents, BarcodeFormat.QR_CODE, 0, 0, hints);
            BitMatrix scaled = new QRCodeWriter().encode(contents, BarcodeFormat.QR_CODE,
                    modules.getWidth() * moduleSize, modules.getHeight() * moduleSize, hints);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            MatrixToImageWriter.writeToStream(scaled, "PNG", out);
            return out.toByteArray();
        } catch (WriterException e) {
            throw new IllegalArgumentException("The data does not fit into a QR code: "
                    + compressed.length + " bytes after compression", e);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static BufferedImage readPng(byte[] file) {
        if (file.length < PNG_SIGNATURE.length
                || !Arrays.equals(Arrays.copyOf(file, PNG_SIGNATURE.length), PNG_SIGNATURE)) {
            throw new ImportFileException("The file is not a PNG image");
        }
        try (ImageInputStream input = ImageIO.createImageInputStream(new ByteArrayInputStream(file))) {
            Iterator<ImageReader> readers = ImageIO.getImageReaders(input);
            if (!readers.hasNext()) {
                throw new ImportFileException("The PNG image cannot be read");
            }
            ImageReader reader = readers.next();
            try {
                reader.setInput(input, true, true);
                if (reader.getWidth(0) > MAX_IMAGE_SIDE || reader.getHeight(0) > MAX_IMAGE_SIDE) {
                    throw new ImportFileException("The image is too large: at most "
                            + MAX_IMAGE_SIDE + "×" + MAX_IMAGE_SIDE + " pixels are allowed");
                }
                return reader.read(0);
            } finally {
                reader.dispose();
            }
        } catch (IOException | RuntimeException e) {
            if (e instanceof ImportFileException importFailure) {
                throw importFailure;
            }
            throw new ImportFileException("The PNG image is damaged and cannot be read");
        }
    }

    private static byte[] readQrCode(BufferedImage image) {
        BufferedImageLuminanceSource source = new BufferedImageLuminanceSource(image);
        List<BinaryBitmap> bitmaps = List.of(
                new BinaryBitmap(new HybridBinarizer(source)),
                new BinaryBitmap(new GlobalHistogramBinarizer(source)));
        Map<DecodeHintType, Object> search = Map.of(
                DecodeHintType.TRY_HARDER, Boolean.TRUE,
                DecodeHintType.POSSIBLE_FORMATS, List.of(BarcodeFormat.QR_CODE));
        Map<DecodeHintType, Object> pure = Map.of(
                DecodeHintType.PURE_BARCODE, Boolean.TRUE,
                DecodeHintType.POSSIBLE_FORMATS, List.of(BarcodeFormat.QR_CODE));
        Result result = null;
        boolean damaged = false;
        for (Map<DecodeHintType, Object> hints : List.of(search, pure)) {
            for (BinaryBitmap bitmap : bitmaps) {
                try {
                    result = new QRCodeReader().decode(bitmap, hints);
                    break;
                } catch (NotFoundException e) {
                    // Try the next way.
                } catch (ChecksumException | FormatException e) {
                    damaged = true;
                }
            }
            if (result != null) {
                break;
            }
        }
        if (result == null) {
            throw new ImportFileException(damaged
                    ? "The QR code in the image is damaged and cannot be read"
                    : "No QR code was found in the image");
        }
        Object segments = result.getResultMetadata() == null ? null
                : result.getResultMetadata().get(ResultMetadataType.BYTE_SEGMENTS);
        if (!(segments instanceof List<?> parts) || parts.isEmpty()) {
            throw new ImportFileException("The QR code holds text, not the compressed data of an import file");
        }
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        for (Object part : parts) {
            bytes.writeBytes((byte[]) part);
        }
        return bytes.toByteArray();
    }

    static byte[] deflate(byte[] data) {
        Deflater deflater = new Deflater(Deflater.BEST_COMPRESSION);
        try {
            deflater.setInput(data);
            deflater.finish();
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            while (!deflater.finished()) {
                out.write(buffer, 0, deflater.deflate(buffer));
            }
            return out.toByteArray();
        } finally {
            deflater.end();
        }
    }

    static byte[] inflate(byte[] data) {
        Inflater inflater = new Inflater();
        try {
            inflater.setInput(data);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            while (!inflater.finished()) {
                int length = inflater.inflate(buffer);
                if (length == 0 && (inflater.needsInput() || inflater.needsDictionary())) {
                    throw new ImportFileException("The data in the QR code is cut short and cannot be decompressed");
                }
                out.write(buffer, 0, length);
                if (out.size() > MAX_INFLATED_BYTES) {
                    throw new ImportFileException("The decompressed data is too large: at most "
                            + MAX_INFLATED_BYTES / 1024 + " KiB are allowed");
                }
            }
            return out.toByteArray();
        } catch (DataFormatException e) {
            throw new ImportFileException("The data in the QR code is not compressed by Deflate (zlib format)");
        } finally {
            inflater.end();
        }
    }
}
