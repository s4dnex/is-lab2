package sadnex.is.util;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import org.springframework.stereotype.Component;
import sadnex.is.dto.request.ImportFileRequest;
import sadnex.is.dto.response.FieldErrorResponse;
import sadnex.is.exception.ImportFileException;
import tools.jackson.core.JacksonException;
import tools.jackson.core.exc.StreamReadException;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.ObjectReader;
import tools.jackson.databind.json.JsonMapper;

import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.Comparator;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Component
public class ImportFileReader {
    static final int MAX_REPORTED_ERRORS = 100;

    private static final Pattern RECORD_INDEX = Pattern.compile("^labWorks\\[(\\d+)]");

    private final ObjectReader reader;
    private final Validator validator;

    public ImportFileReader(JsonMapper jsonMapper, Validator validator) {
        this.reader = jsonMapper.readerFor(ImportFileRequest.class)
                .with(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
                .with(DeserializationFeature.FAIL_ON_NULL_FOR_PRIMITIVES);
        this.validator = validator;
    }

    public ImportFileRequest read(byte[] json) {
        ImportFileRequest file = parse(decodeUtf8(json));
        if (!ImportFileRequest.FORMAT.equals(file.format())) {
            throw new ImportFileException("The file is not an import file: its format must be \""
                    + ImportFileRequest.FORMAT + "\"",
                    List.of(new FieldErrorResponse("format", "Must be \"" + ImportFileRequest.FORMAT + "\"")));
        }
        if (file.version() == null || file.version() != ImportFileRequest.VERSION) {
            throw new ImportFileException("Version " + file.version() + " of the import format is not supported",
                    List.of(new FieldErrorResponse("version", "Must be " + ImportFileRequest.VERSION)));
        }
        List<FieldErrorResponse> errors = validator.validate(file).stream()
                .map(ImportFileReader::toError)
                .sorted(BY_RECORD)
                .toList();
        if (!errors.isEmpty()) {
            throw invalid(errors);
        }
        return file;
    }

    public static ImportFileException invalid(List<FieldErrorResponse> errors) {
        String message = "The file has " + errors.size() + " error(s), nothing was imported";
        return new ImportFileException(message, errors.stream().limit(MAX_REPORTED_ERRORS).toList());
    }

    private static String decodeUtf8(byte[] json) {
        try {
            return StandardCharsets.UTF_8.newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(json))
                    .toString();
        } catch (CharacterCodingException e) {
            throw new ImportFileException("The data in the QR code is not UTF-8 text");
        }
    }

    private ImportFileRequest parse(String json) {
        ImportFileRequest file;
        try {
            file = reader.readValue(json);
        } catch (StreamReadException e) {
            throw new ImportFileException("The data in the QR code is not valid JSON (line "
                    + e.getLocation().getLineNr() + ", column " + e.getLocation().getColumnNr() + ")");
        } catch (JacksonException e) {
            String path = getPath(e);
            throw new ImportFileException("The file has 1 error(s), nothing was imported",
                    List.of(new FieldErrorResponse(path.isEmpty() ? "file" : path, describe(e))));
        }
        if (file == null) {
            throw new ImportFileException("The file is empty");
        }
        return file;
    }

    private static String getPath(JacksonException e) {
        StringBuilder path = new StringBuilder();
        for (JacksonException.Reference reference : e.getPath()) {
            if (reference.getPropertyName() != null) {
                if (!path.isEmpty()) {
                    path.append('.');
                }
                path.append(reference.getPropertyName());
            } else if (reference.getIndex() >= 0) {
                path.append('[').append(reference.getIndex()).append(']');
            }
        }
        return path.toString();
    }

    private static String describe(JacksonException e) {
        String message = e.getOriginalMessage();
        if (message.startsWith("Unrecognized property")) {
            return "Unknown field";
        }
        if (message.contains("not one of the values accepted for Enum class")) {
            int start = message.indexOf('[');
            int end = message.indexOf(']', start);
            return start >= 0 && end > start
                    ? "Invalid value, allowed values: " + message.substring(start + 1, end)
                    : "Invalid value";
        }
        return "Invalid value";
    }

    private static FieldErrorResponse toError(ConstraintViolation<ImportFileRequest> violation) {
        String path = violation.getPropertyPath().toString().replace(".<list element>", "");
        return new FieldErrorResponse(path, violation.getMessage());
    }

    public static final Comparator<FieldErrorResponse> BY_RECORD = Comparator
            .comparingInt((FieldErrorResponse error) -> getRecordIndex(error.field()))
            .thenComparing(FieldErrorResponse::field);

    private static int getRecordIndex(String path) {
        Matcher matcher = RECORD_INDEX.matcher(path);
        return matcher.find() ? Integer.parseInt(matcher.group(1)) : -1;
    }
}
