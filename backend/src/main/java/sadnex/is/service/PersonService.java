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
import sadnex.is.dto.request.PersonFilter;
import sadnex.is.dto.request.PersonRequest;
import sadnex.is.dto.response.PageResponse;
import sadnex.is.dto.response.PersonResponse;
import sadnex.is.entity.LabWork;
import sadnex.is.entity.Location;
import sadnex.is.entity.Person;
import sadnex.is.event.ChangeAction;
import sadnex.is.event.ChangeEvent;
import sadnex.is.event.EntityType;
import sadnex.is.exception.InvalidFieldException;
import sadnex.is.exception.FieldConflictException;
import sadnex.is.exception.NotFoundException;
import sadnex.is.mapper.PersonMapper;
import sadnex.is.repository.LocationRepository;
import sadnex.is.repository.PersonRepository;
import sadnex.is.security.CurrentUser;
import sadnex.is.security.OwnershipGuard;

import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
public class PersonService {
    public static final String PASSPORT_ID_TAKEN = "A person with this passport ID already exists";

    private final PersonRepository personRepository;
    private final LocationRepository locationRepository;
    private final PersonMapper mapper;
    private final ApplicationEventPublisher events;
    private final CurrentUser currentUser;
    private final OwnershipGuard guard;

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public PageResponse<PersonResponse> findAll(PersonFilter filter, Pageable pageable) {
        Specification<Person> matching = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (StringUtils.hasLength(filter.name())) {
                predicates.add(cb.equal(root.get("name"), filter.name()));
            }
            if (filter.eyeColor() != null) {
                predicates.add(cb.equal(root.get("eyeColor"), filter.eyeColor()));
            }
            if (filter.hairColor() != null) {
                predicates.add(cb.equal(root.get("hairColor"), filter.hairColor()));
            }
            if (StringUtils.hasLength(filter.locationName())) {
                predicates.add(cb.equal(root.join("location").get("name"), filter.locationName()));
            }
            if (StringUtils.hasLength(filter.passportID())) {
                predicates.add(cb.equal(root.get("passportID"), filter.passportID()));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };
        return PageResponse.of(personRepository.findAll(matching, pageable), mapper::toResponse);
    }

    @Transactional(readOnly = true)
    public PersonResponse findById(Long id) {
        return personRepository.findById(id)
                .map(mapper::toResponse)
                .orElseThrow(() -> NotFoundException.withPersonMessage(id));
    }

    @Transactional(isolation = Isolation.SERIALIZABLE)
    public PersonResponse create(PersonRequest request) {
        Person person = new Person();
        person.setOwner(currentUser.getAccount());
        Location location = request.locationId() == null ? null
                : locationRepository.findById(request.locationId())
                .orElseThrow(() -> new InvalidFieldException(
                        "locationId", NotFoundException.withLocationMessage(request.locationId()).getMessage()));
        mapper.apply(request, location, person);
        checkPassportID(request.passportID(), null);
        personRepository.saveAndFlush(person);
        PersonResponse response = mapper.toResponse(person);
        events.publishEvent(new ChangeEvent(EntityType.PERSON, ChangeAction.CREATED, person.getId(), response));
        return response;
    }

    @Transactional(isolation = Isolation.SERIALIZABLE)
    public PersonResponse update(Long id, PersonRequest request) {
        Person person = personRepository.findById(id)
                .orElseThrow(() -> NotFoundException.withPersonMessage(id));
        guard.requireModifiable(person);
        Location location = request.locationId() == null ? null
                : locationRepository.findById(request.locationId())
                .orElseThrow(() -> new InvalidFieldException(
                        "locationId", NotFoundException.withLocationMessage(request.locationId()).getMessage()));
        mapper.apply(request, location, person);
        checkPassportID(request.passportID(), id);
        personRepository.flush();
        PersonResponse response = mapper.toResponse(person);
        events.publishEvent(new ChangeEvent(EntityType.PERSON, ChangeAction.UPDATED, id, response));
        return response;
    }

    @Transactional(isolation = Isolation.REPEATABLE_READ)
    public void delete(Long id) {
        Person person = personRepository.findById(id)
                .orElseThrow(() -> NotFoundException.withPersonMessage(id));
        guard.requireModifiable(person);
        guard.requireCascadeAllowed(person.getLabWorks());
        List<Integer> labWorkIds = person.getLabWorks().stream().map(LabWork::getId).toList();
        personRepository.delete(person);
        personRepository.flush();
        labWorkIds.forEach(labWorkId -> events.publishEvent(
                new ChangeEvent(EntityType.LABWORK, ChangeAction.DELETED, labWorkId, null)));
        events.publishEvent(new ChangeEvent(EntityType.PERSON, ChangeAction.DELETED, id, null));
    }

    private void checkPassportID(String passportID, Long personId) {
        if (passportID == null) {
            return;
        }
        boolean taken = personId == null
                ? personRepository.existsByPassportID(passportID)
                : personRepository.existsByPassportIDAndIdNot(passportID, personId);
        if (taken) {
            throw new FieldConflictException("passportID", PASSPORT_ID_TAKEN);
        }
    }
}
