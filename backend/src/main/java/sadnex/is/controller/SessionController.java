package sadnex.is.controller;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.util.UriComponentsBuilder;
import sadnex.is.dto.request.SessionRequest;
import sadnex.is.dto.response.UserResponse;
import sadnex.is.exception.UnauthorizedException;
import sadnex.is.mapper.UserMapper;
import sadnex.is.security.CurrentUser;
import sadnex.is.security.TokenCookies;
import sadnex.is.security.Tokens;
import sadnex.is.security.UserPrincipal;
import sadnex.is.service.SessionService;

@RestController
@RequestMapping(SessionController.PATH)
@RequiredArgsConstructor
public class SessionController {
    static final String PATH = "/api/sessions";

    private static final String CURRENT = "current";

    private final AuthenticationManager authenticationManager;
    private final SessionService sessions;
    private final TokenCookies cookies;
    private final CurrentUser currentUser;
    private final UserMapper mapper;

    @PostMapping
    public ResponseEntity<UserResponse> signIn(@Valid @RequestBody SessionRequest credentials,
                                               HttpServletRequest request,
                                               UriComponentsBuilder uri) {
        Authentication authentication = authenticationManager.authenticate(
                UsernamePasswordAuthenticationToken.unauthenticated(credentials.username(), credentials.password()));
        UserPrincipal principal = (UserPrincipal) authentication.getPrincipal();
        cookies.getRefreshToken(request).ifPresent(sessions::close);
        Tokens tokens = sessions.open(principal);
        return ResponseEntity.created(uri.path(PATH + "/" + CURRENT).build().toUri())
                .headers(cookies.create(tokens, request))
                .body(mapper.toResponse(principal));
    }

    @GetMapping("/" + CURRENT)
    public UserResponse getCurrent() {
        return mapper.toResponse(currentUser.getPrincipal());
    }

    @PostMapping("/" + CURRENT + "/tokens")
    public ResponseEntity<Void> renew(HttpServletRequest request) {
        Tokens tokens = cookies.getRefreshToken(request)
                .flatMap(sessions::renew)
                .orElseThrow(UnauthorizedException::new);
        return ResponseEntity.noContent().headers(cookies.create(tokens, request)).build();
    }

    @DeleteMapping("/" + CURRENT)
    public ResponseEntity<Void> signOut(HttpServletRequest request) {
        cookies.getRefreshToken(request).ifPresent(sessions::close);
        return ResponseEntity.noContent().headers(cookies.expired(request)).build();
    }
}
