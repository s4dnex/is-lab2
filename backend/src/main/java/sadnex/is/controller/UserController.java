package sadnex.is.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.util.UriComponentsBuilder;
import sadnex.is.dto.request.RegistrationRequest;
import sadnex.is.dto.response.UserResponse;
import sadnex.is.service.UserService;

@RestController
@RequestMapping(UserController.PATH)
@RequiredArgsConstructor
public class UserController {
    static final String PATH = "/api/users";

    private final UserService service;
    
    @PostMapping
    public ResponseEntity<UserResponse> register(@Valid @RequestBody RegistrationRequest request,
                                                 UriComponentsBuilder uri) {
        UserResponse user = service.register(request);
        return ResponseEntity.created(uri.path(PATH + "/{id}").build(user.id())).body(user);
    }

    @GetMapping("/{id}")
    public UserResponse get(@PathVariable Long id) {
        return service.findById(id);
    }
}
