package sadnex.is.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import sadnex.is.exception.InvalidFieldException;

import java.util.Set;

public record PageParams(
        @Min(0) Integer page,
        @Min(1) @Max(100) Integer size,
        String sort,
        @Pattern(regexp = "asc|desc", message = "Allowed values: asc, desc") String order
) {

    private static final int DEFAULT_SIZE = 10;
    private static final String DEFAULT_SORT = "id";

    public Pageable toPageable(Set<String> sortableProperties) {
        String property = sort == null || sort.isEmpty() ? DEFAULT_SORT : sort;
        if (!sortableProperties.contains(property)) {
            throw new InvalidFieldException("sort", "Sorting by this column is not supported");
        }
        Sort.Direction direction = "desc".equals(order) ? Sort.Direction.DESC : Sort.Direction.ASC;
        Sort sorting = Sort.by(direction, property);
        if (!DEFAULT_SORT.equals(property)) {
            sorting = sorting.and(Sort.by(DEFAULT_SORT));
        }
        return PageRequest.of(page == null ? 0 : page, size == null ? DEFAULT_SIZE : size, sorting);
    }
}
