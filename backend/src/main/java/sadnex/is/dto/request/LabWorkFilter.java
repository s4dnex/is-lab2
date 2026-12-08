package sadnex.is.dto.request;

import sadnex.is.entity.Difficulty;

public record LabWorkFilter(
        String name,
        String description,
        Difficulty difficulty,
        String disciplineName,
        String authorName
) {
}
