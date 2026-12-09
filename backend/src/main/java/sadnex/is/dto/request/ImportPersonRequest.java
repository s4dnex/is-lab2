package sadnex.is.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import sadnex.is.entity.Color;

import java.time.LocalDate;

public record ImportPersonRequest(
        @NotBlank String name,
        @NotNull Color eyeColor,
        @NotNull Color hairColor,
        @Valid LocationRequest location,
        @NotNull LocalDate birthday,
        @NotNull @Positive Integer weight,
        String passportID
) {
}
