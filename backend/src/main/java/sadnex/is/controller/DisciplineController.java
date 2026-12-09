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
import sadnex.is.dto.request.DisciplineRequest;
import sadnex.is.dto.request.PageParams;
import sadnex.is.dto.response.DisciplineResponse;
import sadnex.is.dto.response.LabWorkResponse;
import sadnex.is.dto.response.PageResponse;
import sadnex.is.service.DisciplineService;
import sadnex.is.service.LabWorkOperationsService;

import java.util.Set;

@RestController
@RequestMapping(DisciplineController.PATH)
@RequiredArgsConstructor
public class DisciplineController {
    static final String PATH = "/api/disciplines";

    private static final Set<String> SORTABLE = Set.of("id", "name", "selfStudyHours", "labsCount");

    private final DisciplineService service;
    private final LabWorkOperationsService operations;

    @GetMapping
    public PageResponse<DisciplineResponse> list(@Valid PageParams pageParams,
                                                 @RequestParam(required = false) String name) {
        return service.findAll(name, pageParams.toPageable(SORTABLE));
    }

    @PostMapping
    public ResponseEntity<DisciplineResponse> create(@Valid @RequestBody DisciplineRequest request, UriComponentsBuilder uri) {
        DisciplineResponse created = service.create(request);
        return ResponseEntity.created(uri.path(PATH + "/{id}").build(created.id())).body(created);
    }

    @GetMapping("/{id}")
    public DisciplineResponse get(@PathVariable Long id) {
        return service.findById(id);
    }

    @PutMapping("/{id}")
    public DisciplineResponse update(@PathVariable Long id, @Valid @RequestBody DisciplineRequest request) {
        return service.update(id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        service.delete(id);
    }

    @PutMapping("/{id}/labworks/{labWorkId}")
    public LabWorkResponse addLabWork(@PathVariable Long id, @PathVariable Integer labWorkId) {
        return operations.addToDiscipline(labWorkId, id);
    }
}
