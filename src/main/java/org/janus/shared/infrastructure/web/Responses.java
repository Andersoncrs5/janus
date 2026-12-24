package org.janus.shared.infrastructure.web;

import jakarta.ws.rs.core.Response;
import org.janus.shared.domain.page.Page;
import org.janus.shared.domain.result.Result;

import java.util.function.Function;

/**
 * Turns the result of a use case into the HTTP response.
 */
public final class Responses {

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
            return problem(result.getStatus(), result.getFirstError());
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
            return problem(result.getStatus(), result.getFirstError());
        }
        return Response.status(result.getStatus()).entity(result.getData().map(toBody)).build();
    }

    public static Response problem(int status, String detail) {
        return problem(Problem.of(status, detail));
    }

    public static Response problem(Problem problem) {
        return Response.status(problem.status()).type(Problem.MEDIA_TYPE).entity(problem).build();
    }
}
