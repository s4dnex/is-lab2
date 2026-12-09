package sadnex.is.entity;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotNull;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.Setter;
import org.eclipse.persistence.annotations.BatchFetch;
import org.eclipse.persistence.annotations.BatchFetchType;

import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "coordinates")
@Getter
@Setter
public class Coordinates implements Owned {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    @Setter(AccessLevel.NONE)
    private Long id;

    @NotNull
    @ManyToOne(optional = false)
    @BatchFetch(BatchFetchType.IN)
    @JoinColumn(name = "owner_id", nullable = false, updatable = false)
    private User owner;

    @NotNull
    @DecimalMin(value = "-249", inclusive = false)
    @Column(name = "x", columnDefinition = "BIGINT NOT NULL CHECK (x > -249)")
    private Long x;

    @Max(63)
    @Column(name = "y", columnDefinition = "INTEGER NOT NULL CHECK (y <= 63)")
    private int y;

    @OneToMany(mappedBy = "coordinates", cascade = CascadeType.REMOVE)
    @Setter(AccessLevel.NONE)
    private List<LabWork> labWorks = new ArrayList<>();
}
