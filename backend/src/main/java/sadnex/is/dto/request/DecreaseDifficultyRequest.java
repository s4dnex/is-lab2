package sadnex.is.dto.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record DecreaseDifficultyRequest(
        @NotNull @Positive Integer steps
) {
}
