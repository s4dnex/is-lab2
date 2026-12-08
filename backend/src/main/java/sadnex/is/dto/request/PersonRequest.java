package sadnex.is.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import sadnex.is.entity.Color;

import java.time.LocalDate;

public record PersonRequest(
        @NotBlank String name,
        @NotNull Color eyeColor,
        @NotNull Color hairColor,
        Long locationId,
        @NotNull LocalDate birthday,
        @NotNull @Positive Integer weight,
        String passportID
) {
}
