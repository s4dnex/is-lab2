package sadnex.is.dto.request;

import jakarta.validation.constraints.NotNull;
import sadnex.is.validation.Finite;

public record LocationRequest(
        @NotNull @Finite Float x,
        @NotNull @Finite Float y,
        @NotNull @Finite Float z,
        @NotNull String name
) {
}
