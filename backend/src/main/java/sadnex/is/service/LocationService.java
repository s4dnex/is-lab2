package sadnex.is.service;

import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import sadnex.is.dto.request.LocationRequest;
import sadnex.is.dto.response.LocationResponse;
import sadnex.is.dto.response.PageResponse;
import sadnex.is.entity.LabWork;
import sadnex.is.entity.Location;
import sadnex.is.entity.Owned;
import sadnex.is.entity.Person;
import sadnex.is.event.ChangeAction;
import sadnex.is.event.ChangeEvent;
import sadnex.is.event.EntityType;
import sadnex.is.exception.NotFoundException;
import sadnex.is.mapper.LocationMapper;
import sadnex.is.repository.LocationRepository;
import sadnex.is.security.CurrentUser;
import sadnex.is.security.OwnershipGuard;

import java.util.List;
import java.util.stream.Stream;

@Service
@RequiredArgsConstructor
public class LocationService {
    private final LocationRepository locationRepository;
    private final LocationMapper mapper;
    private final ApplicationEventPublisher events;
    private final CurrentUser currentUser;
    private final OwnershipGuard guard;

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public PageResponse<LocationResponse> findAll(String name, Pageable pageable) {
        Specification<Location> matching = (root, query, cb) -> StringUtils.hasLength(name)
                ? cb.equal(root.get("name"), name)
                : cb.conjunction();
        return PageResponse.of(locationRepository.findAll(matching, pageable), mapper::toResponse);
    }

    @Transactional(readOnly = true)
    public LocationResponse findById(Long id) {
        return locationRepository.findById(id)
                .map(mapper::toResponse)
                .orElseThrow(() -> NotFoundException.withLocationMessage(id));
    }

    @Transactional
    public LocationResponse create(LocationRequest request) {
        Location location = new Location();
        location.setOwner(currentUser.getAccount());
        mapper.apply(request, location);
        locationRepository.saveAndFlush(location);
        LocationResponse response = mapper.toResponse(location);
        events.publishEvent(new ChangeEvent(EntityType.LOCATION, ChangeAction.CREATED, location.getId(), response));
        return response;
    }

    @Transactional(isolation = Isolation.REPEATABLE_READ)
    public LocationResponse update(Long id, LocationRequest request) {
        Location location = locationRepository.findById(id)
                .orElseThrow(() -> NotFoundException.withLocationMessage(id));
        guard.requireModifiable(location);
        mapper.apply(request, location);
        locationRepository.flush();
        LocationResponse response = mapper.toResponse(location);
        events.publishEvent(new ChangeEvent(EntityType.LOCATION, ChangeAction.UPDATED, id, response));
        return response;
    }

    @Transactional(isolation = Isolation.REPEATABLE_READ)
    public void delete(Long id) {
        Location location = locationRepository.findById(id)
                .orElseThrow(() -> NotFoundException.withLocationMessage(id));
        guard.requireModifiable(location);
        List<LabWork> labWorks = location.getPersons().stream()
                .flatMap(person -> person.getLabWorks().stream())
                .toList();
        guard.requireCascadeAllowed(
                Stream.<Owned>concat(location.getPersons().stream(), labWorks.stream()).toList());
        List<Long> personIds = location.getPersons().stream().map(Person::getId).toList();
        List<Integer> labWorkIds = labWorks.stream().map(LabWork::getId).toList();
        locationRepository.delete(location);
        locationRepository.flush();
        labWorkIds.forEach(labWorkId -> events.publishEvent(
                new ChangeEvent(EntityType.LABWORK, ChangeAction.DELETED, labWorkId, null)));
        personIds.forEach(personId -> events.publishEvent(
                new ChangeEvent(EntityType.PERSON, ChangeAction.DELETED, personId, null)));
        events.publishEvent(new ChangeEvent(EntityType.LOCATION, ChangeAction.DELETED, id, null));
    }
}
