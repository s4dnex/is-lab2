package sadnex.is.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record RegistrationRequest(
        @NotBlank
        @Size(min = 3, max = 32)
        @Pattern(regexp = "[A-Za-z0-9_.-]*", message = "Use only Latin letters, digits and the characters _ . -")
        String username,

        @NotBlank
        @Size(min = 6, max = 72)
        String password
) {
}
