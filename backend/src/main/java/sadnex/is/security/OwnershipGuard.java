package sadnex.is.security;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import sadnex.is.entity.Owned;
import sadnex.is.exception.ConflictException;
import sadnex.is.exception.ForbiddenException;

import java.util.Collection;

@Component
@RequiredArgsConstructor
public class OwnershipGuard {
    private final CurrentUser currentUser;

    public void requireModifiable(Owned target) {
        if (!canModify(target)) {
            throw new ForbiddenException("Only the owner or an administrator can change this object");
        }
    }

    public void requireCascadeAllowed(Collection<? extends Owned> dependents) {
        long foreign = dependents.stream().filter(dependent -> !canModify(dependent)).count();
        if (foreign > 0) {
            throw new ConflictException("The object cannot be deleted: " + foreign
                    + " related object(s) would be deleted with it, and they belong to other users."
                    + " Only an administrator can delete it");
        }
    }

    private boolean canModify(Owned target) {
        UserPrincipal principal = currentUser.getPrincipal();
        return principal.isAdmin() || target.getOwner().getId() == principal.getId();
    }
}
