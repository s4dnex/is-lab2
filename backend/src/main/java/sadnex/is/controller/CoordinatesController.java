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
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.util.UriComponentsBuilder;
import sadnex.is.dto.request.CoordinatesRequest;
import sadnex.is.dto.request.PageParams;
import sadnex.is.dto.response.CoordinatesResponse;
import sadnex.is.dto.response.PageResponse;
import sadnex.is.service.CoordinatesService;

import java.util.Set;

@RestController
@RequestMapping(CoordinatesController.PATH)
@RequiredArgsConstructor
public class CoordinatesController {
    static final String PATH = "/api/coordinates";

    private static final Set<String> SORTABLE = Set.of("id", "x", "y");

    private final CoordinatesService service;

    @GetMapping
    public PageResponse<CoordinatesResponse> list(@Valid PageParams pageParams) {
        return service.findAll(pageParams.toPageable(SORTABLE));
    }

    @PostMapping
    public ResponseEntity<CoordinatesResponse> create(@Valid @RequestBody CoordinatesRequest request, UriComponentsBuilder uri) {
        CoordinatesResponse created = service.create(request);
        return ResponseEntity.created(uri.path(PATH + "/{id}").build(created.id())).body(created);
    }

    @GetMapping("/{id}")
    public CoordinatesResponse get(@PathVariable Long id) {
        return service.findById(id);
    }

    @PutMapping("/{id}")
    public CoordinatesResponse update(@PathVariable Long id, @Valid @RequestBody CoordinatesRequest request) {
        return service.update(id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        service.delete(id);
    }
}
