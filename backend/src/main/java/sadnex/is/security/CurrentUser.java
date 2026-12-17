package sadnex.is.security;

import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import sadnex.is.entity.User;
import sadnex.is.exception.UnauthorizedException;
import sadnex.is.repository.UserRepository;

@Component
@RequiredArgsConstructor
public class CurrentUser {
    private final UserRepository users;

    public UserPrincipal getPrincipal() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.getPrincipal() instanceof UserPrincipal principal) {
            return principal;
        }
        throw new UnauthorizedException();
    }

    public User getAccount() {
        return users.findById(getPrincipal().getId()).orElseThrow(UnauthorizedException::new);
    }
}
