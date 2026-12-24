package org.janus.shared.infrastructure.web;

import jakarta.ws.rs.core.HttpHeaders;
import jakarta.ws.rs.core.Response;
import org.janus.shared.domain.page.Page;
import org.janus.shared.domain.result.Result;

import java.time.Duration;
import java.util.List;
import java.util.function.Function;

/**
 * Turns the result of a use case into the HTTP response.
 */
public final class Responses {

    private static final String CHALLENGE = "Bearer realm=\"janus\"";

    private Responses() {
    }

    public static <T> Response of(Result<T> result, String message) {
        return of(result, Function.identity(), message);
    }

    /**
     * @param toBody converts the value into what the client may see
     */
    public static <T, R> Response of(Result<T> result, Function<? super T, ? extends R> toBody, String message) {
        if (result.isFailure()) {
            return failure(result);
        }
        if (result.getStatus() == 204) {
            return Response.noContent().build();
        }
        R body = result.getData() == null ? null : toBody.apply(result.getData());
        return Response.status(result.getStatus()).entity(ResponseHTTP.ok(body, message)).build();
    }

    /**
     * A page describes itself, so it is not wrapped in the envelope.
     */
    public static <T, R> Response page(Result<Page<T>> result, Function<T, R> toBody) {
        if (result.isFailure()) {
            return failure(result);
        }
        return Response.status(result.getStatus()).entity(result.getData().map(toBody)).build();
    }

    public static Response problem(int status, String detail) {
        return problem(Problem.of(status, detail));
    }

    /**
     * A 401 says how to authenticate, and when the problem is the token itself (RFC 6750).
     */
    public static Response problem(Problem problem) {
        Response.ResponseBuilder response = body(problem);
        if (problem.status() == 401) {
            response.header(HttpHeaders.WWW_AUTHENTICATE, Problem.INVALID_TOKEN.equals(problem.code())
                    ? CHALLENGE + ", error=\"" + Problem.INVALID_TOKEN + "\""
                    : CHALLENGE);
        }
        return response.build();
    }

    /**
     * Asks a user who is logged in to prove again who they are (RFC 9470).
     *
     * @param maxAge how long ago they may have done it
     */
    public static Response stepUp(Duration maxAge) {
        String detail = "Confirm who you are before you do this";
        String challenge = "%s, error=\"%s\", error_description=\"%s\", max_age=\"%d\""
                .formatted(CHALLENGE, Problem.STEP_UP_REQUIRED, detail, maxAge.toSeconds());
        return body(Problem.of(401, detail, Problem.STEP_UP_REQUIRED, List.of()))
                .header(HttpHeaders.WWW_AUTHENTICATE, challenge)
                .build();
    }

    private static Response.ResponseBuilder body(Problem problem) {
        return Response.status(problem.status()).type(Problem.MEDIA_TYPE).entity(problem);
    }

    private static Response failure(Result<?> result) {
        Response response = problem(Problem.of(result));
        if (result.getRetryAfter() == null) {
            return response;
        }
        long seconds = result.getRetryAfter().plusSeconds(1).minusNanos(1).toSeconds();
        return Response.fromResponse(response).header(HttpHeaders.RETRY_AFTER, seconds).build();
    }
}
