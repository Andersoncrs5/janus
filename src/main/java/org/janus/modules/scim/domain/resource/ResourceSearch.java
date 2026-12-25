package org.janus.modules.scim.domain.resource;

import jakarta.annotation.Nullable;
import org.janus.modules.scim.domain.filter.Filter;
import org.janus.modules.scim.domain.schema.AttributePath;

/**
 * What somebody looks for.
 *
 * @param filter     {@code null} for everything
 * @param sortBy     {@code null} for the order in which they came
 * @param startIndex the first one, where they count from one
 * @param count      at most so many. With none of them, the answer only says how many there are
 */
public record ResourceSearch(
        @Nullable Filter filter,
        @Nullable AttributePath sortBy,
        boolean descending,
        long startIndex,
        int count
) {
}
