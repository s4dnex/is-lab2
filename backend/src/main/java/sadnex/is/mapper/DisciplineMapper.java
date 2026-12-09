package sadnex.is.mapper;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import sadnex.is.dto.request.DisciplineRequest;
import sadnex.is.dto.response.DisciplineResponse;
import sadnex.is.entity.Discipline;

@Component
@RequiredArgsConstructor
public class DisciplineMapper {
    private final UserMapper userMapper;

    public DisciplineResponse toResponse(Discipline discipline) {
        if (discipline == null) {
            return null;
        }
        return new DisciplineResponse(
                discipline.getId(),
                discipline.getName(),
                discipline.getSelfStudyHours(),
                discipline.getLabsCount(),
                userMapper.toOwnerResponse(discipline.getOwner())
        );
    }

    public void apply(DisciplineRequest request, Discipline discipline) {
        discipline.setName(request.name());
        discipline.setSelfStudyHours(request.selfStudyHours());
        discipline.setLabsCount(request.labsCount());
    }
}
