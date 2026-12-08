package sadnex.is.dto.response;

import sadnex.is.entity.Difficulty;

import java.time.Instant;

public record LabWorkResponse(
        Integer id,
        String name,
        CoordinatesResponse coordinates,
        Instant creationDate,
        String description,
        Difficulty difficulty,
        DisciplineResponse discipline,
        Double minimalPoint,
        PersonResponse author,
        OwnerResponse owner
) {
}
