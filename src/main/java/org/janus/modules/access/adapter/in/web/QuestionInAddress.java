package org.janus.modules.access.adapter.in.web;

import jakarta.ws.rs.core.MultivaluedMap;
import org.janus.modules.access.domain.AccessQuestion;
import org.janus.modules.access.domain.Match;
import org.janus.shared.domain.result.FieldError;
import org.janus.shared.domain.result.Result;

import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

/**
 * Reads what a gateway asks in the address of a request.
 */
final class QuestionInAddress {

    private static final Set<String> NAMES = Set.of("role", "permission", "match", "audience");

    private QuestionInAddress() {
    }

    /**
     * Refuses what it does not understand. Otherwise a gateway with a wrong name in its settings would believe that
     * somebody checked what it asks for.
     */
    static Result<AccessQuestion> read(MultivaluedMap<String, String> query) {
        List<FieldError> problems = query.entrySet().stream()
                .flatMap(parameter -> problemsOf(parameter.getKey(), parameter.getValue()))
                .toList();
        if (!problems.isEmpty()) {
            return Result.invalid("The question is not right", problems);
        }
        String match = query.getFirst("match");
        return Result.ok(new AccessQuestion(
                valuesOf("role", query), valuesOf("permission", query), match == null ? null : Match.valueOf(match)));
    }

    private static Stream<FieldError> problemsOf(String name, List<String> values) {
        if (!NAMES.contains(name)) {
            return Stream.of(new FieldError(name, "does not exist"));
        }
        if (name.equals("match")) {
            return values.stream().filter(value -> !value.equals("ALL") && !value.equals("ANY")).limit(1)
                    .map(_ -> new FieldError(name, "must be ALL or ANY"));
        }
        return values.stream().filter(String::isBlank).limit(1)
                .map(_ -> new FieldError(name, "must not be blank"));
    }

    private static Set<String> valuesOf(String name, MultivaluedMap<String, String> query) {
        return Set.copyOf(query.getOrDefault(name, List.of()));
    }
}
