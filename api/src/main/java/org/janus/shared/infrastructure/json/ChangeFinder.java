package org.janus.shared.infrastructure.json;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.shared.domain.event.FieldChange;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Compares how a record looked before with how it looks after, so that others hear what changed and not only that
 * something did.
 */
@ApplicationScoped
@RequiredArgsConstructor
public class ChangeFinder {

    /**
     * These change with every other field.
     */
    private static final Set<String> BOOKKEEPING = Set.of("createdAt", "updatedAt", "version");

    private final JsonCodec json;

    /**
     * @param before what clients saw of the record, not the entity itself, which is the same object before and after
     * @return the fields that are not the same, in the order that the record has them
     */
    public <T> List<FieldChange> between(T before, T after) {
        Map<String, Object> old = json.fieldsOf(before);
        return json.fieldsOf(after).entrySet().stream()
                .filter(field -> !BOOKKEEPING.contains(field.getKey()))
                .map(field -> new FieldChange(field.getKey(), old.get(field.getKey()), field.getValue()))
                .filter(change -> !Objects.equals(change.from(), change.to()))
                .toList();
    }
}
