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
import sadnex.is.dto.request.PageParams;
import sadnex.is.dto.request.PersonFilter;
import sadnex.is.dto.request.PersonRequest;
import sadnex.is.dto.response.LabWorkCountResponse;
import sadnex.is.dto.response.PageResponse;
import sadnex.is.dto.response.PersonResponse;
import sadnex.is.service.LabWorkOperationsService;
import sadnex.is.service.PersonService;

import java.util.Set;

@RestController
@RequestMapping(PersonController.PATH)
@RequiredArgsConstructor
public class PersonController {
    static final String PATH = "/api/persons";

    private static final Set<String> SORTABLE = Set.of(
            "id", "name", "eyeColor", "hairColor", "location.name", "birthday", "weight", "passportID");

    private final PersonService service;
    private final LabWorkOperationsService operations;

    @GetMapping
    public PageResponse<PersonResponse> list(@Valid PageParams pageParams, PersonFilter filter) {
        return service.findAll(filter, pageParams.toPageable(SORTABLE));
    }

    @PostMapping
    public ResponseEntity<PersonResponse> create(@Valid @RequestBody PersonRequest request, UriComponentsBuilder uri) {
        PersonResponse created = service.create(request);
        return ResponseEntity.created(uri.path(PATH + "/{id}").build(created.id())).body(created);
    }

    @GetMapping("/{id}")
    public PersonResponse get(@PathVariable Long id) {
        return service.findById(id);
    }

    @PutMapping("/{id}")
    public PersonResponse update(@PathVariable Long id, @Valid @RequestBody PersonRequest request) {
        return service.update(id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        service.delete(id);
    }

    @GetMapping("/{id}/labworks/count")
    public LabWorkCountResponse countLabWorks(@PathVariable Long id) {
        return operations.countByAuthor(id);
    }
}
