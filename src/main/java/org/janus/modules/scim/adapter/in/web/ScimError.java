package org.janus.modules.scim.adapter.in.web;

import com.fasterxml.jackson.annotation.JsonInclude;
import jakarta.annotation.Nullable;
import org.janus.modules.scim.domain.resource.ScimProblem;
import org.janus.shared.infrastructure.web.Problem;

import java.util.List;
import java.util.Optional;

import static java.util.stream.Collectors.joining;

/**
 * Body of every refusal, as in RFC 7644, section 3.12.
 *
 * @param status   as a text, because the protocol wants it like that
 * @param scimType what kind of mistake it is, when the status does not say enough
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
record ScimError(List<String> schemas, String status, @Nullable String scimType, String detail) {

    private static final int BAD_REQUEST = 400;

    static ScimError of(Problem problem) {
        return new ScimError(List.of(Scim.ERROR), String.valueOf(problem.status()), typeOf(problem), detailOf(problem));
    }

    private static @Nullable String typeOf(Problem problem) {
        return ScimProblem.of(problem.code())
                .or(() -> problem.status() == BAD_REQUEST ? Optional.of(general(problem)) : Optional.empty())
                .map(ScimProblem::getValue)
                .orElse(null);
    }

    /**
     * Something refused the request before SCIM saw it: a field is wrong, or nobody could even read the body.
     */
    private static ScimProblem general(Problem problem) {
        return problem.errors().isEmpty() ? ScimProblem.INVALID_SYNTAX : ScimProblem.INVALID_VALUE;
    }

    private static String detailOf(Problem problem) {
        return problem.errors().isEmpty()
                ? problem.detail()
                : problem.errors().stream()
                        .map(error -> error.field() + " " + error.message())
                        .collect(joining(", ", problem.detail() + ": ", ""));
    }
}
