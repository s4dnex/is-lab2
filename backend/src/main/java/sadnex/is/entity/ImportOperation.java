package sadnex.is.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.validation.constraints.NotNull;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.Setter;
import org.eclipse.persistence.annotations.BatchFetch;
import org.eclipse.persistence.annotations.BatchFetchType;

import java.time.Instant;

@Entity
@Table(name = "import_operation", indexes = @Index(name = "import_operation_user_idx", columnList = "user_id"))
@Getter
@Setter
public class ImportOperation {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    @Setter(AccessLevel.NONE)
    private Long id;

    @NotNull
    @ManyToOne(optional = false)
    @BatchFetch(BatchFetchType.IN)
    @JoinColumn(name = "user_id", nullable = false, updatable = false)
    private User user;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private ImportStatus status;

    @Column(name = "file_name", columnDefinition = "TEXT")
    private String fileName;

    @NotNull
    @Column(name = "started_at", updatable = false, columnDefinition = "TIMESTAMP WITH TIME ZONE NOT NULL")
    private Instant startedAt;

    @Column(name = "finished_at", columnDefinition = "TIMESTAMP WITH TIME ZONE")
    private Instant finishedAt;

    @Column(name = "added_count", columnDefinition = "INTEGER CHECK (added_count >= 0)")
    private Integer addedCount;

    @Column(name = "error", columnDefinition = "TEXT")
    private String error;
}
