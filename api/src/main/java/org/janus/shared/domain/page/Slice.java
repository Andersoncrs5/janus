package org.janus.shared.domain.page;

import jakarta.annotation.Nullable;

import java.util.List;
import java.util.function.Function;
import java.util.function.ToLongFunction;

/**
 * Some of many records, where nobody counts how many there are.
 *
 * @param next where the ones that come after these start, {@code null} when there are none
 */
public record Slice<T>(List<T> content, @Nullable Long next) {

    /**
     * @param found one more than the size when there is more
     */
    public static <T> Slice<T> of(List<T> found, int size, ToLongFunction<T> id) {
        if (found.size() <= size) {
            return new Slice<>(found, null);
        }
        List<T> content = found.subList(0, size);
        return new Slice<>(content, id.applyAsLong(content.getLast()));
    }

    public <R> Slice<R> map(Function<? super T, ? extends R> mapper) {
        return new Slice<>(content.stream().<R>map(mapper).toList(), next);
    }
}
