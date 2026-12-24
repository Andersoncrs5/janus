package org.janus.shared.infrastructure.web;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.OffsetDateTime;

/**
 * Envelope of every successful answer. Errors use {@link Problem}.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ResponseHTTP<T>(
        T data,
        String message,
        boolean success,
        String traceId,
        OffsetDateTime timestamp
) {

    public static <T> ResponseHTTP<T> ok(T data, String message) {
        return new ResponseHTTP<>(data, message, true, Problem.currentTraceId(), OffsetDateTime.now());
    }
}
