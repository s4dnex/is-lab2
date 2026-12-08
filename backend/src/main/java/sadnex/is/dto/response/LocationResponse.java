package sadnex.is.dto.response;

public record LocationResponse(
        Long id,
        float x,
        float y,
        float z,
        String name,
        OwnerResponse owner
) {
}
