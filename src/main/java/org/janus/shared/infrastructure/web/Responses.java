package org.janus.shared.infrastructure.web;

import jakarta.ws.rs.core.HttpHeaders;
import jakarta.ws.rs.core.Response;
import org.janus.shared.domain.page.Page;
import org.janus.shared.domain.result.Result;
import org.jboss.resteasy.reactive.RestResponse;

import java.util.List;
import java.util.function.Function;

/**
 * Turns the result of a use case into the HTTP response.
 */
public final class Responses {

    private static final String CHALLENGE = "Bearer realm=\"janus\"";

    private Responses() {
    }

    public static <T> RestResponse<Answer<T>> of(Result<T> result, String message) {
        return of(result, Function.identity(), message);
    }

    /**
     * @param toBody converts the value into what the client may see
     */
    public static <T, R> RestResponse<Answer<R>> of(
            Result<T> result, Function<? super T, ? extends R> toBody, String message) {
        if (result.isFailure()) {
            return failure(result);
        }
        if (result.getStatus() == 204) {
            return RestResponse.noContent();
        }
        R body = result.getData() == null ? null : toBody.apply(result.getData());
        return answer(result.getStatus(), Answer.ok(body, message));
    }

    /**
     * A page describes itself, so it is not wrapped in the envelope.
     */
    public static <T, R> RestResponse<Page<R>> page(Result<Page<T>> result, Function<T, R> toBody) {
        if (result.isFailure()) {
            return failure(result);
        }
        return answer(result.getStatus(), result.getData().map(toBody));
    }

    public static Response problem(Result<?> failure) {
        return failure(failure).toResponse();
    }

    public static Response problem(int status, String detail) {
        return problem(Problem.of(status, detail));
    }

    public static Response problem(Problem problem) {
        return describe(problem).build().toResponse();
    }

    /**
     * Asks a user who is logged in to prove better who they are (RFC 9470).
     *
     * @param requirement parameter of the challenge that says what is missing
     */
    public static Response stepUp(String code, String detail, String requirement) {
        String challenge = "%s, error=\"%s\", error_description=\"%s\", %s"
                .formatted(CHALLENGE, Problem.STEP_UP_REQUIRED, detail, requirement);
        return body(Problem.of(401, detail, code, List.of()))
                .header(HttpHeaders.WWW_AUTHENTICATE, challenge)
                .build()
                .toResponse();
    }

    /**
     * The body of a failure is always a {@link Problem}, whatever the endpoint would have answered.
     */
    @SuppressWarnings("unchecked")
    private static <T> RestResponse<T> failure(Result<?> result) {
        RestResponse.ResponseBuilder<Problem> response = describe(Problem.of(result));
        if (result.getRetryAfter() != null) {
            response.header(HttpHeaders.RETRY_AFTER, result.getRetryAfter().plusSeconds(1).minusNanos(1).toSeconds());
        }
        return (RestResponse<T>) response.build();
    }

    /**
     * A 401 says how to authenticate, and when the problem is the token itself (RFC 6750).
     */
    private static RestResponse.ResponseBuilder<Problem> describe(Problem problem) {
        RestResponse.ResponseBuilder<Problem> response = body(problem);
        if (problem.status() == 401) {
            response.header(HttpHeaders.WWW_AUTHENTICATE, Problem.INVALID_TOKEN.equals(problem.code())
                    ? CHALLENGE + ", error=\"" + Problem.INVALID_TOKEN + "\""
                    : CHALLENGE);
        }
        return response;
    }

    private static RestResponse.ResponseBuilder<Problem> body(Problem problem) {
        return answering(problem.status(), problem).type(Problem.MEDIA_TYPE);
    }

    private static <T> RestResponse<T> answer(int status, T body) {
        return answering(status, body).build();
    }

    private static <T> RestResponse.ResponseBuilder<T> answering(int status, T body) {
        return RestResponse.ResponseBuilder.<T>create(status).entity(body);
    }
}
