package sadnex.is.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import sadnex.is.entity.Difficulty;
import sadnex.is.validation.Finite;

public record LabWorkRequest(
        @NotBlank String name,
        @NotNull Long coordinatesId,
        String description,
        Difficulty difficulty,
        Long disciplineId,
        @NotNull @Positive @Finite Double minimalPoint,
        @NotNull Long authorId
) {
}
