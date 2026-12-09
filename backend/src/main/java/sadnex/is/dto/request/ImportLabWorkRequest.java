package sadnex.is.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import sadnex.is.entity.Difficulty;
import sadnex.is.validation.Finite;

public record ImportLabWorkRequest(
        @NotBlank String name,
        @NotNull @Valid CoordinatesRequest coordinates,
        String description,
        Difficulty difficulty,
        @Valid DisciplineRequest discipline,
        @NotNull @Positive @Finite Double minimalPoint,
        @NotNull @Valid ImportPersonRequest author
) {
}
