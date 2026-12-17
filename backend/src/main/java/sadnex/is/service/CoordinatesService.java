package sadnex.is.service;

import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import sadnex.is.dto.request.CoordinatesRequest;
import sadnex.is.dto.response.CoordinatesResponse;
import sadnex.is.dto.response.PageResponse;
import sadnex.is.entity.Coordinates;
import sadnex.is.entity.LabWork;
import sadnex.is.event.ChangeAction;
import sadnex.is.event.ChangeEvent;
import sadnex.is.event.EntityType;
import sadnex.is.exception.NotFoundException;
import sadnex.is.mapper.CoordinatesMapper;
import sadnex.is.repository.CoordinatesRepository;
import sadnex.is.security.CurrentUser;
import sadnex.is.security.OwnershipGuard;

import java.util.List;

@Service
@RequiredArgsConstructor
public class CoordinatesService {
    private final CoordinatesRepository coordinatesRepository;
    private final CoordinatesMapper mapper;
    private final ApplicationEventPublisher events;
    private final CurrentUser currentUser;
    private final OwnershipGuard guard;

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public PageResponse<CoordinatesResponse> findAll(Pageable pageable) {
        return PageResponse.of(coordinatesRepository.findAll(pageable), mapper::toResponse);
    }

    @Transactional(readOnly = true)
    public CoordinatesResponse findById(Long id) {
        return coordinatesRepository.findById(id)
                .map(mapper::toResponse)
                .orElseThrow(() -> NotFoundException.withCoordinatesMessage(id));
    }

    @Transactional
    public CoordinatesResponse create(CoordinatesRequest request) {
        Coordinates coordinates = new Coordinates();
        coordinates.setOwner(currentUser.getAccount());
        mapper.apply(request, coordinates);
        coordinatesRepository.saveAndFlush(coordinates);
        CoordinatesResponse response = mapper.toResponse(coordinates);
        events.publishEvent(new ChangeEvent(EntityType.COORDINATES, ChangeAction.CREATED, coordinates.getId(), response));
        return response;
    }

    @Transactional(isolation = Isolation.REPEATABLE_READ)
    public CoordinatesResponse update(Long id, CoordinatesRequest request) {
        Coordinates coordinates = coordinatesRepository.findById(id)
                .orElseThrow(() -> NotFoundException.withCoordinatesMessage(id));
        guard.requireModifiable(coordinates);
        mapper.apply(request, coordinates);
        coordinatesRepository.flush();
        CoordinatesResponse response = mapper.toResponse(coordinates);
        events.publishEvent(new ChangeEvent(EntityType.COORDINATES, ChangeAction.UPDATED, id, response));
        return response;
    }

    @Transactional(isolation = Isolation.REPEATABLE_READ)
    public void delete(Long id) {
        Coordinates coordinates = coordinatesRepository.findById(id)
                .orElseThrow(() -> NotFoundException.withCoordinatesMessage(id));
        guard.requireModifiable(coordinates);
        guard.requireCascadeAllowed(coordinates.getLabWorks());
        List<Integer> labWorkIds = coordinates.getLabWorks().stream().map(LabWork::getId).toList();
        coordinatesRepository.delete(coordinates);
        coordinatesRepository.flush();
        labWorkIds.forEach(labWorkId -> events.publishEvent(
                new ChangeEvent(EntityType.LABWORK, ChangeAction.DELETED, labWorkId, null)));
        events.publishEvent(new ChangeEvent(EntityType.COORDINATES, ChangeAction.DELETED, id, null));
    }
}
