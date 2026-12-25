package org.janus.modules.scim.domain.resource;

import java.util.List;
import java.util.function.Function;

/**
 * A part of what somebody looks for.
 *
 * @param total      how many there are in all
 * @param startIndex which one is the first one here. They count from one
 */
public record Found<T>(long total, long startIndex, List<T> items) {

    public <R> Found<R> map(Function<T, R> mapper) {
        return new Found<>(total, startIndex, items.stream().map(mapper).toList());
    }
}
