package sadnex.is.mapper;

import org.springframework.stereotype.Component;
import sadnex.is.dto.response.OwnerResponse;
import sadnex.is.dto.response.UserResponse;
import sadnex.is.entity.User;
import sadnex.is.security.UserPrincipal;

@Component
public class UserMapper {
    public UserResponse toResponse(User user) {
        return new UserResponse(user.getId(), user.getUsername(), user.getRole());
    }

    public UserResponse toResponse(UserPrincipal principal) {
        return new UserResponse(principal.getId(), principal.getUsername(), principal.getRole());
    }

    public OwnerResponse toOwnerResponse(User user) {
        return new OwnerResponse(user.getId(), user.getUsername());
    }
}
