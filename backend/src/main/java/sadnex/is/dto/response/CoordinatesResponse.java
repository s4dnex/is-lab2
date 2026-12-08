package sadnex.is.dto.response;

public record CoordinatesResponse(
        Long id,
        Long x,
        int y,
        OwnerResponse owner
) {
}
