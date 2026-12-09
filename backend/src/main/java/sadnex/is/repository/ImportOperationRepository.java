package sadnex.is.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import sadnex.is.entity.ImportOperation;
import sadnex.is.entity.ImportStatus;

import java.time.Instant;
import java.util.Optional;

public interface ImportOperationRepository extends JpaRepository<ImportOperation, Long> {
    Page<ImportOperation> findAllByUserId(Long userId, Pageable pageable);

    Optional<ImportOperation> findByIdAndUserId(Long id, Long userId);

    @Modifying
    @Query("update ImportOperation o set o.status = :failed, o.finishedAt = :now, o.error = :error"
            + " where o.status = :inProgress")
    int failAllInProgress(@Param("inProgress") ImportStatus inProgress,
                          @Param("failed") ImportStatus failed,
                          @Param("now") Instant now,
                          @Param("error") String error);
}
