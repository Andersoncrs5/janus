package org.janus.shared.domain.filter;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import jakarta.ws.rs.QueryParam;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;
import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * Which part of a list somebody wants to see, and in which order.
 */
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@ConsistentFilter
public class PageFilterDTO {

    public static final int MAX_SIZE = 100;

    /**
     * Columns, with commas between them, such as {@code name,createdAt:asc}. {@link SortableBy} says which ones there
     * are.
     */
    @Size(max = 20)
    @QueryParam("orders")
    private @Nullable List<@Size(max = 300) String> orders;

    @Min(0)
    @QueryParam("page")
    private int page;

    @Min(1)
    @Max(MAX_SIZE)
    @QueryParam("size")
    @Builder.Default
    private int size = 20;

    public long getOffset() {
        return (long) page * size;
    }
}
