package sadnex.is.dto.response;

public record DisciplineResponse(
        Long id,
        String name,
        long selfStudyHours,
        Long labsCount,
        OwnerResponse owner
) {
}
