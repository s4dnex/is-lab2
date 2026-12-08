package sadnex.is.exception;

import lombok.Getter;
import sadnex.is.dto.response.FieldErrorResponse;

import java.util.List;

@Getter
public class ImportFileException extends RuntimeException {
    private final List<FieldErrorResponse> errors;
    private final Long operationId;

    public ImportFileException(String message) {
        this(message, List.of(), null);
    }

    public ImportFileException(String message, List<FieldErrorResponse> errors) {
        this(message, errors, null);
    }

    private ImportFileException(String message, List<FieldErrorResponse> errors, Long operationId) {
        super(message);
        this.errors = List.copyOf(errors);
        this.operationId = operationId;
    }

    public ImportFileException withOperationId(long operationId) {
        return new ImportFileException(getMessage(), errors, operationId);
    }
}
