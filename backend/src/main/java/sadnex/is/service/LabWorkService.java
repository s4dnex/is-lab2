package sadnex.is.service;

import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import sadnex.is.dto.request.LabWorkFilter;
import sadnex.is.dto.request.LabWorkRequest;
import sadnex.is.dto.response.LabWorkResponse;
import sadnex.is.dto.response.PageResponse;
import sadnex.is.entity.Coordinates;
import sadnex.is.entity.Discipline;
import sadnex.is.entity.LabWork;
import sadnex.is.entity.Person;
import sadnex.is.event.ChangeAction;
import sadnex.is.event.ChangeEvent;
import sadnex.is.event.EntityType;
import sadnex.is.exception.InvalidFieldException;
import sadnex.is.exception.FieldConflictException;
import sadnex.is.exception.NotFoundException;
import sadnex.is.mapper.LabWorkMapper;
import sadnex.is.repository.CoordinatesRepository;
import sadnex.is.repository.DisciplineRepository;
import sadnex.is.repository.LabWorkRepository;
import sadnex.is.repository.PersonRepository;
import sadnex.is.security.CurrentUser;
import sadnex.is.security.OwnershipGuard;

import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
public class LabWorkService {
    public static final String NAME_TAKEN = "The discipline already has a lab work with this name";

    private final LabWorkRepository labWorkRepository;
    private final CoordinatesRepository coordinatesRepository;
    private final DisciplineRepository disciplineRepository;
    private final PersonRepository personRepository;
    private final LabWorkMapper mapper;
    private final ApplicationEventPublisher events;
    private final CurrentUser currentUser;
    private final OwnershipGuard guard;

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public PageResponse<LabWorkResponse> findAll(LabWorkFilter filter, Pageable pageable) {
        Specification<LabWork> matching = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (StringUtils.hasLength(filter.name())) {
                predicates.add(cb.equal(root.get("name"), filter.name()));
            }
            if (StringUtils.hasLength(filter.description())) {
                predicates.add(cb.equal(root.get("description"), filter.description()));
            }
            if (filter.difficulty() != null) {
                predicates.add(cb.equal(root.get("difficulty"), filter.difficulty()));
            }
            if (StringUtils.hasLength(filter.disciplineName())) {
                predicates.add(cb.equal(root.join("discipline").get("name"), filter.disciplineName()));
            }
            if (StringUtils.hasLength(filter.authorName())) {
                predicates.add(cb.equal(root.join("author").get("name"), filter.authorName()));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };
        return PageResponse.of(labWorkRepository.findAll(matching, pageable), mapper::toResponse);
    }

    @Transactional(readOnly = true)
    public LabWorkResponse findById(Integer id) {
        return labWorkRepository.findById(id)
                .map(mapper::toResponse)
                .orElseThrow(() -> NotFoundException.withLabWorkMessage(id));
    }

    @Transactional(isolation = Isolation.SERIALIZABLE)
    public LabWorkResponse create(LabWorkRequest request) {
        LabWork labWork = new LabWork();
        labWork.setOwner(currentUser.getAccount());
        apply(request, labWork);
        checkName(request.name(), request.disciplineId(), null);
        labWorkRepository.saveAndFlush(labWork);
        LabWorkResponse response = mapper.toResponse(labWork);
        events.publishEvent(new ChangeEvent(EntityType.LABWORK, ChangeAction.CREATED, labWork.getId(), response));
        return response;
    }

    @Transactional(isolation = Isolation.SERIALIZABLE)
    public LabWorkResponse update(Integer id, LabWorkRequest request) {
        LabWork labWork = labWorkRepository.findById(id)
                .orElseThrow(() -> NotFoundException.withLabWorkMessage(id));
        guard.requireModifiable(labWork);
        apply(request, labWork);
        checkName(request.name(), request.disciplineId(), id);
        labWorkRepository.flush();
        LabWorkResponse response = mapper.toResponse(labWork);
        events.publishEvent(new ChangeEvent(EntityType.LABWORK, ChangeAction.UPDATED, id, response));
        return response;
    }

    @Transactional(isolation = Isolation.REPEATABLE_READ)
    public void delete(Integer id) {
        LabWork labWork = labWorkRepository.findById(id)
                .orElseThrow(() -> NotFoundException.withLabWorkMessage(id));
        guard.requireModifiable(labWork);
        labWorkRepository.delete(labWork);
        labWorkRepository.flush();
        events.publishEvent(new ChangeEvent(EntityType.LABWORK, ChangeAction.DELETED, id, null));
    }

    private void apply(LabWorkRequest request, LabWork labWork) {
        Coordinates coordinates = coordinatesRepository.findById(request.coordinatesId())
                .orElseThrow(() -> new InvalidFieldException(
                        "coordinatesId", NotFoundException.withCoordinatesMessage(request.coordinatesId()).getMessage()));
        Discipline discipline = request.disciplineId() == null ? null
                : disciplineRepository.findById(request.disciplineId())
                .orElseThrow(() -> new InvalidFieldException(
                        "disciplineId", NotFoundException.withDisciplineMessage(request.disciplineId()).getMessage()));
        Person author = personRepository.findById(request.authorId())
                .orElseThrow(() -> new InvalidFieldException(
                        "authorId", NotFoundException.withPersonMessage(request.authorId()).getMessage()));
        mapper.apply(request, coordinates, discipline, author, labWork);
    }

    private void checkName(String name, Long disciplineId, Integer labWorkId) {
        if (disciplineId == null) {
            return;
        }
        boolean taken = labWorkId == null
                ? labWorkRepository.existsByNameAndDisciplineId(name, disciplineId)
                : labWorkRepository.existsByNameAndDisciplineIdAndIdNot(name, disciplineId, labWorkId);
        if (taken) {
            throw new FieldConflictException("name", NAME_TAKEN);
        }
    }
}
