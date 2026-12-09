package sadnex.is.dto.request;

import jakarta.validation.constraints.NotBlank;

public record SessionRequest(
        @NotBlank String username,
        @NotBlank String password
) {
}
