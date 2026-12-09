package sadnex.is.mapper;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import sadnex.is.dto.request.CoordinatesRequest;
import sadnex.is.dto.response.CoordinatesResponse;
import sadnex.is.entity.Coordinates;

@Component
@RequiredArgsConstructor
public class CoordinatesMapper {
    private final UserMapper userMapper;

    public CoordinatesResponse toResponse(Coordinates coordinates) {
        return new CoordinatesResponse(coordinates.getId(), coordinates.getX(), coordinates.getY(),
                userMapper.toOwnerResponse(coordinates.getOwner()));
    }

    public void apply(CoordinatesRequest request, Coordinates coordinates) {
        coordinates.setX(request.x());
        coordinates.setY(request.y());
    }
}
