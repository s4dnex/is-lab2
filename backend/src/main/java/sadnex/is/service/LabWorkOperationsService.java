package sadnex.is.service;

import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import sadnex.is.dto.response.LabWorkCountResponse;
import sadnex.is.dto.response.LabWorkResponse;
import sadnex.is.dto.response.MinimalPointSumResponse;
import sadnex.is.entity.LabWork;
import sadnex.is.event.ChangeAction;
import sadnex.is.event.ChangeEvent;
import sadnex.is.event.EntityType;
import sadnex.is.exception.ConflictException;
import sadnex.is.exception.NotFoundException;
import sadnex.is.mapper.LabWorkMapper;
import sadnex.is.repository.DisciplineRepository;
import sadnex.is.repository.LabWorkOperationsRepository;
import sadnex.is.repository.LabWorkRepository;
import sadnex.is.repository.PersonRepository;
import sadnex.is.security.OwnershipGuard;

@Service
@RequiredArgsConstructor
public class LabWorkOperationsService {
    private final LabWorkOperationsRepository operations;
    private final LabWorkRepository labWorkRepository;
    private final DisciplineRepository disciplineRepository;
    private final PersonRepository personRepository;
    private final LabWorkMapper mapper;
    private final ApplicationEventPublisher events;
    private final OwnershipGuard guard;

    @Transactional(readOnly = true)
    public MinimalPointSumResponse sumMinimalPoint() {
        return new MinimalPointSumResponse(operations.sumMinimalPoint());
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public LabWorkResponse findWithMaxDescription() {
        return operations.findIdWithMaxDescription()
                .flatMap(labWorkRepository::findById)
                .map(mapper::toResponse)
                .orElseThrow(() -> new NotFoundException("No lab work has a description"));
    }

    @Transactional(readOnly = true)
    public LabWorkCountResponse countByAuthor(Long authorId) {
        if (!personRepository.existsById(authorId)) {
            throw NotFoundException.withPersonMessage(authorId);
        }
        return new LabWorkCountResponse(operations.countByAuthor(authorId));
    }

    @Transactional
    public LabWorkResponse decreaseDifficulty(Integer labWorkId, int steps) {
        LabWork labWork = findModifiableLabWork(labWorkId);

        operations.decreaseDifficulty(labWorkId, steps);
        LabWorkResponse response = mapper.toResponse(operations.reload(labWork));
        events.publishEvent(new ChangeEvent(EntityType.LABWORK, ChangeAction.UPDATED, labWorkId, response));
        return response;
    }

    @Transactional(isolation = Isolation.SERIALIZABLE)
    public LabWorkResponse addToDiscipline(Integer labWorkId, Long disciplineId) {
        LabWork labWork = findModifiableLabWork(labWorkId);

        if (!disciplineRepository.existsById(disciplineId)) {
            throw NotFoundException.withDisciplineMessage(disciplineId);
        }
        if (!disciplineId.equals(labWork.getDiscipline() == null ? null : labWork.getDiscipline().getId())
                && labWorkRepository.existsByNameAndDisciplineId(labWork.getName(), disciplineId)) {
            throw new ConflictException("The discipline already has a lab work named " + labWork.getName());
        }

        operations.addToDiscipline(labWorkId, disciplineId);
        LabWorkResponse response = mapper.toResponse(operations.reload(labWork));
        events.publishEvent(new ChangeEvent(EntityType.LABWORK, ChangeAction.UPDATED, labWorkId, response));
        return response;
    }

    private LabWork findModifiableLabWork(Integer labWorkId) {
        LabWork labWork = labWorkRepository.findById(labWorkId)
                .orElseThrow(() -> NotFoundException.withLabWorkMessage(labWorkId));
        guard.requireModifiable(labWork);
        return labWork;
    }
}
