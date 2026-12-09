package sadnex.is.controller;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.context.SecurityContextHolderStrategy;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.util.UriComponentsBuilder;
import sadnex.is.dto.request.SessionRequest;
import sadnex.is.dto.response.UserResponse;
import sadnex.is.mapper.UserMapper;
import sadnex.is.security.CurrentUser;
import sadnex.is.security.UserPrincipal;

@RestController
@RequestMapping(SessionController.PATH)
@RequiredArgsConstructor
public class SessionController {
    static final String PATH = "/api/sessions";

    private static final String CURRENT = "current";

    private final SecurityContextHolderStrategy contextHolder = SecurityContextHolder.getContextHolderStrategy();
    private final SecurityContextLogoutHandler logoutHandler = new SecurityContextLogoutHandler();

    private final AuthenticationManager authenticationManager;
    private final SecurityContextRepository securityContextRepository;
    private final CurrentUser currentUser;
    private final UserMapper mapper;

    @PostMapping
    public ResponseEntity<UserResponse> signIn(@Valid @RequestBody SessionRequest credentials,
                                               HttpServletRequest request,
                                               HttpServletResponse response,
                                               UriComponentsBuilder uri) {
        Authentication authentication = authenticationManager.authenticate(
                UsernamePasswordAuthenticationToken.unauthenticated(credentials.username(), credentials.password()));
        if (request.getSession(false) != null) {
            request.changeSessionId();
        }
        SecurityContext context = contextHolder.createEmptyContext();
        context.setAuthentication(authentication);
        contextHolder.setContext(context);
        securityContextRepository.saveContext(context, request, response);
        return ResponseEntity.created(uri.path(PATH + "/" + CURRENT).build().toUri())
                .body(mapper.toResponse((UserPrincipal) authentication.getPrincipal()));
    }

    @GetMapping("/" + CURRENT)
    public UserResponse current() {
        return mapper.toResponse(currentUser.principal());
    }

    @DeleteMapping("/" + CURRENT)
    public ResponseEntity<Void> signOut(HttpServletRequest request, HttpServletResponse response) {
        logoutHandler.logout(request, response, contextHolder.getContext().getAuthentication());
        return ResponseEntity.noContent().build();
    }
}
