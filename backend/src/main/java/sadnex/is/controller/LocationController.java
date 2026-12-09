package sadnex.is.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.util.UriComponentsBuilder;
import sadnex.is.dto.request.LocationRequest;
import sadnex.is.dto.request.PageParams;
import sadnex.is.dto.response.LocationResponse;
import sadnex.is.dto.response.PageResponse;
import sadnex.is.service.LocationService;

import java.util.Set;

@RestController
@RequestMapping(LocationController.PATH)
@RequiredArgsConstructor
public class LocationController {
    static final String PATH = "/api/locations";

    private static final Set<String> SORTABLE = Set.of("id", "x", "y", "z", "name");

    private final LocationService service;

    @GetMapping
    public PageResponse<LocationResponse> list(@Valid PageParams pageParams,
                                               @RequestParam(required = false) String name) {
        return service.findAll(name, pageParams.toPageable(SORTABLE));
    }

    @PostMapping
    public ResponseEntity<LocationResponse> create(@Valid @RequestBody LocationRequest request, UriComponentsBuilder uri) {
        LocationResponse created = service.create(request);
        return ResponseEntity.created(uri.path(PATH + "/{id}").build(created.id())).body(created);
    }

    @GetMapping("/{id}")
    public LocationResponse get(@PathVariable Long id) {
        return service.findById(id);
    }

    @PutMapping("/{id}")
    public LocationResponse update(@PathVariable Long id, @Valid @RequestBody LocationRequest request) {
        return service.update(id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        service.delete(id);
    }
}
