package sadnex.is.security;

import lombok.Getter;
import org.springframework.security.core.CredentialsContainer;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import sadnex.is.entity.Role;
import sadnex.is.entity.User;

import java.util.Collection;
import java.util.List;

public final class UserPrincipal implements UserDetails, CredentialsContainer {
    @Getter
    private final long id;
    private final String username;
    @Getter
    private final Role role;
    private String passwordHash;

    private UserPrincipal(long id, String username, Role role, String passwordHash) {
        this.id = id;
        this.username = username;
        this.role = role;
        this.passwordHash = passwordHash;
    }

    public static UserPrincipal of(User user) {
        return new UserPrincipal(user.getId(), user.getUsername(), user.getRole(), user.getPasswordHash());
    }

    public static UserPrincipal of(long id, String username, Role role) {
        return new UserPrincipal(id, username, role, null);
    }

    public boolean isAdmin() {
        return role == Role.ADMIN;
    }

    @Override
    public String getUsername() {
        return username;
    }

    @Override
    public String getPassword() {
        return passwordHash;
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return List.of(new SimpleGrantedAuthority("ROLE_" + role.name()));
    }

    @Override
    public void eraseCredentials() {
        passwordHash = null;
    }
}
