package sadnex.is.service;

import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import sadnex.is.dto.request.RegistrationRequest;
import sadnex.is.dto.response.UserResponse;
import sadnex.is.entity.Role;
import sadnex.is.entity.User;
import sadnex.is.exception.FieldConflictException;
import sadnex.is.exception.NotFoundException;
import sadnex.is.exception.SqlStates;
import sadnex.is.mapper.UserMapper;
import sadnex.is.repository.UserRepository;

@Service
@RequiredArgsConstructor
public class UserService {
    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final UserMapper mapper;

    @Transactional
    public UserResponse register(RegistrationRequest request) {
        if (users.existsByUsername(request.username())) {
            throw usernameTaken();
        }
        User user = new User();
        user.setUsername(request.username());
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setRole(Role.USER);
        try {
            users.saveAndFlush(user);
        } catch (RuntimeException e) {
            if (SqlStates.is(e, SqlStates.UNIQUE_VIOLATION)) {
                throw usernameTaken();
            }
            throw e;
        }
        return mapper.toResponse(user);
    }

    @Transactional(readOnly = true)
    public UserResponse findById(Long id) {
        return users.findById(id)
                .map(mapper::toResponse)
                .orElseThrow(() -> new NotFoundException("User with id " + id + " not found"));
    }

    private static FieldConflictException usernameTaken() {
        return new FieldConflictException("username", "This username is already taken");
    }
}
