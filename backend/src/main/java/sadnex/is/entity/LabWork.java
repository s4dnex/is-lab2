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
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.Setter;
import org.eclipse.persistence.annotations.BatchFetch;
import org.eclipse.persistence.annotations.BatchFetchType;
import org.eclipse.persistence.annotations.JoinFetch;
import org.eclipse.persistence.annotations.JoinFetchType;

import java.time.Instant;

@Entity
@Table(name = "labwork", indexes = @Index(name = "labwork_name_discipline_idx", columnList = "name, discipline_id"))
@Getter
@Setter
public class LabWork implements Owned {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id", columnDefinition = "SERIAL CHECK (id > 0)")
    @Setter(AccessLevel.NONE)
    private Integer id;

    @NotNull
    @ManyToOne(optional = false)
    @BatchFetch(BatchFetchType.IN)
    @JoinColumn(name = "owner_id", nullable = false, updatable = false)
    private User owner;

    @NotBlank
    @Column(name = "name", columnDefinition = "TEXT NOT NULL CHECK (btrim(name) <> '')")
    private String name;

    @NotNull
    @ManyToOne(optional = false)
    @JoinFetch(JoinFetchType.INNER)
    @JoinColumn(name = "coordinates_id", nullable = false)
    private Coordinates coordinates;

    @Column(name = "creation_date", updatable = false,
            columnDefinition = "TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT now()")
    @Setter(AccessLevel.NONE)
    private Instant creationDate;

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(name = "difficulty")
    private Difficulty difficulty;

    @ManyToOne
    @JoinFetch(JoinFetchType.OUTER)
    @JoinColumn(name = "discipline_id")
    private Discipline discipline;

    @NotNull
    @Positive
    @Column(name = "minimal_point", columnDefinition = "DOUBLE PRECISION NOT NULL CHECK (minimal_point > 0)")
    private Double minimalPoint;

    @NotNull
    @ManyToOne(optional = false)
    @BatchFetch(BatchFetchType.IN)
    @JoinColumn(name = "author_id", nullable = false)
    private Person author;

    @PrePersist
    void assignCreationDate() {
        creationDate = Instant.now();
    }
}
