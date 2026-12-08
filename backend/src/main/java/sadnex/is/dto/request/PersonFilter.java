package sadnex.is.dto.request;

import sadnex.is.entity.Color;

public record PersonFilter(
        String name,
        Color eyeColor,
        Color hairColor,
        String locationName,
        String passportID
) {
}
