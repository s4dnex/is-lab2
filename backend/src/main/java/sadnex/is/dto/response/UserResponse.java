package sadnex.is.dto.response;

import sadnex.is.entity.Role;

public record UserResponse(
        Long id,
        String username,
        Role role
) {
}
