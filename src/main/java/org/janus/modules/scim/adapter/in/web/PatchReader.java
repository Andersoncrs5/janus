package org.janus.modules.scim.adapter.in.web;

import jakarta.annotation.Nullable;
import org.janus.modules.scim.domain.patch.PatchAction;
import org.janus.modules.scim.domain.patch.PatchOperation;
import org.janus.modules.scim.domain.resource.ScimProblem;
import org.janus.shared.domain.result.Result;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Reads the changes of a PATCH. Some systems write the names with other capital letters than the protocol.
 */
final class PatchReader {

    private static final int MAX_OPERATIONS = 1000;
    private static final int MAX_PATH = 1000;

    private PatchReader() {
    }

    static Result<List<PatchOperation>> read(Map<String, Object> body) {
        if (!(find(body, "Operations") instanceof List<?> given) || given.isEmpty()) {
            return ScimProblem.INVALID_SYNTAX.because("The body needs 'Operations', with one operation at least");
        }
        if (given.size() > MAX_OPERATIONS) {
            return ScimProblem.INVALID_SYNTAX.because("There may be %d operations at most".formatted(MAX_OPERATIONS));
        }
        List<PatchOperation> operations = new ArrayList<>();
        for (Object one : given) {
            Result<PatchOperation> operation = one instanceof Map<?, ?> parts
                    ? operation(parts)
                    : ScimProblem.INVALID_SYNTAX.because("An operation has 'op', 'path' and 'value'");
            if (operation.isFailure()) {
                return operation.asFailure();
            }
            operations.add(operation.getData());
        }
        return Result.ok(operations);
    }

    private static Result<PatchOperation> operation(Map<?, ?> parts) {
        PatchAction action = find(parts, "op") instanceof String word ? PatchAction.of(word).orElse(null) : null;
        if (action == null) {
            return ScimProblem.INVALID_SYNTAX.because("The 'op' of an operation is add, replace or remove");
        }
        Object path = find(parts, "path");
        if (path != null && !(path instanceof String text && text.length() <= MAX_PATH)) {
            return ScimProblem.INVALID_PATH.because("A 'path' is a text, and not a long one");
        }
        return Result.ok(new PatchOperation(action, (String) path, find(parts, "value")));
    }

    private static @Nullable Object find(Map<?, ?> parts, String name) {
        return parts.entrySet().stream()
                .filter(part -> name.equalsIgnoreCase(part.getKey().toString()))
                .map(Map.Entry::getValue)
                .filter(Objects::nonNull)
                .findFirst()
                .orElse(null);
    }
}
