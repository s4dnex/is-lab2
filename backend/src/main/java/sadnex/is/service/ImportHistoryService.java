package sadnex.is.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.event.EventListener;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import sadnex.is.dto.response.ImportOperationResponse;
import sadnex.is.dto.response.PageResponse;
import sadnex.is.entity.ImportOperation;
import sadnex.is.entity.ImportStatus;
import sadnex.is.event.ChangeAction;
import sadnex.is.event.ChangeEvent;
import sadnex.is.event.EntityType;
import sadnex.is.exception.NotFoundException;
import sadnex.is.mapper.UserMapper;
import sadnex.is.repository.ImportOperationRepository;
import sadnex.is.repository.UserRepository;
import sadnex.is.security.CurrentUser;
import sadnex.is.security.UserPrincipal;

import java.time.Instant;

@Slf4j
@Service
@RequiredArgsConstructor
public class ImportHistoryService {
    private static final int MAX_FILE_NAME_LENGTH = 255;

    private final ImportOperationRepository operations;
    private final UserRepository users;
    private final CurrentUser currentUser;
    private final UserMapper userMapper;
    private final ApplicationEventPublisher events;

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public PageResponse<ImportOperationResponse> findAll(Pageable pageable) {
        UserPrincipal principal = currentUser.principal();
        return PageResponse.of(principal.isAdmin()
                ? operations.findAll(pageable)
                : operations.findAllByUserId(principal.getId(), pageable), this::toResponse);
    }

    @Transactional(readOnly = true)
    public ImportOperationResponse findById(Long id) {
        UserPrincipal principal = currentUser.principal();
        return (principal.isAdmin() ? operations.findById(id) : operations.findByIdAndUserId(id, principal.getId()))
                .map(this::toResponse)
                .orElseThrow(() -> new NotFoundException("Import operation with id " + id + " not found"));
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public long start(long userId, String fileName) {
        ImportOperation operation = new ImportOperation();
        operation.setUser(users.getReferenceById(userId));
        operation.setStatus(ImportStatus.IN_PROGRESS);
        operation.setFileName(fileName == null ? null
                : fileName.substring(0, Math.min(fileName.length(), MAX_FILE_NAME_LENGTH)));
        operation.setStartedAt(Instant.now());
        operations.saveAndFlush(operation);
        publish(operation, ChangeAction.CREATED);
        return operation.getId();
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public ImportOperationResponse succeed(long id, int addedCount) {
        ImportOperation operation = finish(id, ImportStatus.SUCCEEDED);
        operation.setAddedCount(addedCount);
        operations.flush();
        publish(operation, ChangeAction.UPDATED);
        return toResponse(operation);
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void fail(long id, String error) {
        ImportOperation operation = finish(id, ImportStatus.FAILED);
        operation.setError(error);
        operations.flush();
        publish(operation, ChangeAction.UPDATED);
    }

    @EventListener(ApplicationReadyEvent.class)
    @Transactional
    public void failInterrupted() {
        int interrupted = operations.failAllInProgress(ImportStatus.IN_PROGRESS, ImportStatus.FAILED, Instant.now(),
                "Interrupted: the server stopped before the import finished");
        if (interrupted > 0) {
            log.warn("Marked {} interrupted import operation(s) as failed", interrupted);
        }
    }

    private ImportOperation finish(long id, ImportStatus status) {
        ImportOperation operation = operations.findById(id)
                .orElseThrow(() -> new IllegalStateException("Import operation " + id + " disappeared"));
        operation.setStatus(status);
        operation.setFinishedAt(Instant.now());
        return operation;
    }

    private void publish(ImportOperation operation, ChangeAction action) {
        events.publishEvent(new ChangeEvent(EntityType.IMPORT, action, operation.getId(), null));
    }

    private ImportOperationResponse toResponse(ImportOperation operation) {
        return new ImportOperationResponse(
                operation.getId(),
                operation.getStatus(),
                userMapper.toOwnerResponse(operation.getUser()),
                operation.getFileName(),
                operation.getStartedAt(),
                operation.getFinishedAt(),
                operation.getAddedCount(),
                operation.getError());
    }
}
