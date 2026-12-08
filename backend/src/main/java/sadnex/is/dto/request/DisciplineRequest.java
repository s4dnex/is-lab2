package sadnex.is.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record DisciplineRequest(
        @NotBlank String name,
        @NotNull Long selfStudyHours,
        Long labsCount
) {
}
