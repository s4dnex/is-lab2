package sadnex.is.dto.request;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotNull;

public record CoordinatesRequest(
        @NotNull @DecimalMin(value = "-249", inclusive = false) Long x,
        @NotNull @Max(63) Integer y
) {
}
