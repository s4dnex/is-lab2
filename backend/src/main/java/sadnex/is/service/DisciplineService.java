package sadnex.is.service;

import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import sadnex.is.dto.request.DisciplineRequest;
import sadnex.is.dto.response.DisciplineResponse;
import sadnex.is.dto.response.PageResponse;
import sadnex.is.entity.Discipline;
import sadnex.is.entity.LabWork;
import sadnex.is.event.ChangeAction;
import sadnex.is.event.ChangeEvent;
import sadnex.is.event.EntityType;
import sadnex.is.exception.FieldConflictException;
import sadnex.is.exception.NotFoundException;
import sadnex.is.mapper.DisciplineMapper;
import sadnex.is.repository.DisciplineRepository;
import sadnex.is.security.CurrentUser;
import sadnex.is.security.OwnershipGuard;

import java.util.List;

@Service
@RequiredArgsConstructor
public class DisciplineService {
    public static final String NAME_TAKEN = "A discipline with this name already exists";

    private final DisciplineRepository disciplineRepository;
    private final DisciplineMapper mapper;
    private final ApplicationEventPublisher events;
    private final CurrentUser currentUser;
    private final OwnershipGuard guard;

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public PageResponse<DisciplineResponse> findAll(String name, Pageable pageable) {
        Specification<Discipline> matching = (root, query, cb) -> StringUtils.hasLength(name)
                ? cb.equal(root.get("name"), name)
                : cb.conjunction();
        return PageResponse.of(disciplineRepository.findAll(matching, pageable), mapper::toResponse);
    }

    @Transactional(readOnly = true)
    public DisciplineResponse findById(Long id) {
        return disciplineRepository.findById(id)
                .map(mapper::toResponse)
                .orElseThrow(() -> NotFoundException.withDisciplineMessage(id));
    }

    @Transactional(isolation = Isolation.SERIALIZABLE)
    public DisciplineResponse create(DisciplineRequest request) {
        Discipline discipline = new Discipline();
        discipline.setOwner(currentUser.getAccount());
        mapper.apply(request, discipline);
        checkName(request.name(), null);
        disciplineRepository.saveAndFlush(discipline);
        DisciplineResponse response = mapper.toResponse(discipline);
        events.publishEvent(new ChangeEvent(EntityType.DISCIPLINE, ChangeAction.CREATED, discipline.getId(), response));
        return response;
    }

    @Transactional(isolation = Isolation.SERIALIZABLE)
    public DisciplineResponse update(Long id, DisciplineRequest request) {
        Discipline discipline = disciplineRepository.findById(id)
                .orElseThrow(() -> NotFoundException.withDisciplineMessage(id));
        guard.requireModifiable(discipline);
        mapper.apply(request, discipline);
        checkName(request.name(), id);
        disciplineRepository.flush();
        DisciplineResponse response = mapper.toResponse(discipline);
        events.publishEvent(new ChangeEvent(EntityType.DISCIPLINE, ChangeAction.UPDATED, id, response));
        return response;
    }

    @Transactional(isolation = Isolation.REPEATABLE_READ)
    public void delete(Long id) {
        Discipline discipline = disciplineRepository.findById(id)
                .orElseThrow(() -> NotFoundException.withDisciplineMessage(id));
        guard.requireModifiable(discipline);
        guard.requireCascadeAllowed(discipline.getLabWorks());
        List<Integer> labWorkIds = discipline.getLabWorks().stream().map(LabWork::getId).toList();
        disciplineRepository.delete(discipline);
        disciplineRepository.flush();
        labWorkIds.forEach(labWorkId -> events.publishEvent(
                new ChangeEvent(EntityType.LABWORK, ChangeAction.DELETED, labWorkId, null)));
        events.publishEvent(new ChangeEvent(EntityType.DISCIPLINE, ChangeAction.DELETED, id, null));
    }

    private void checkName(String name, Long disciplineId) {
        boolean taken = disciplineId == null
                ? disciplineRepository.existsByName(name)
                : disciplineRepository.existsByNameAndIdNot(name, disciplineId);
        if (taken) {
            throw new FieldConflictException("name", NAME_TAKEN);
        }
    }
}
