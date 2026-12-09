package sadnex.is.mapper;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import sadnex.is.dto.request.LocationRequest;
import sadnex.is.dto.response.LocationResponse;
import sadnex.is.entity.Location;

@Component
@RequiredArgsConstructor
public class LocationMapper {
    private final UserMapper userMapper;

    public LocationResponse toResponse(Location location) {
        if (location == null) {
            return null;
        }
        return new LocationResponse(
                location.getId(),
                location.getX(),
                location.getY(),
                location.getZ(),
                location.getName(),
                userMapper.toOwnerResponse(location.getOwner())
        );
    }

    public void apply(LocationRequest request, Location location) {
        location.setX(request.x());
        location.setY(request.y());
        location.setZ(request.z());
        location.setName(request.name());
    }
}
