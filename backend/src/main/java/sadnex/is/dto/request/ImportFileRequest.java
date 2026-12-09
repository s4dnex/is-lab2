package sadnex.is.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

public record ImportFileRequest(
        @NotNull String format,
        @NotNull Integer version,
        @NotNull
        @Size(min = 1, max = ImportFileRequest.MAX_LAB_WORKS, message = "Must contain from {min} to {max} lab works")
        List<@NotNull @Valid ImportLabWorkRequest> labWorks
) {
    public static final String FORMAT = "labwork-import";
    public static final int VERSION = 1;
    public static final int MAX_LAB_WORKS = 500;
}
