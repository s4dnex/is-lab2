package sadnex.is.dto.response;

import sadnex.is.entity.Color;

import java.time.LocalDate;

public record PersonResponse(
        Long id,
        String name,
        Color eyeColor,
        Color hairColor,
        LocationResponse location,
        LocalDate birthday,
        int weight,
        String passportID,
        OwnerResponse owner
) {
}
