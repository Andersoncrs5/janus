package org.janus.shared.infrastructure.web;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.opentelemetry.api.trace.Span;
import io.opentelemetry.api.trace.SpanContext;
import jakarta.ws.rs.core.Response;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Locale;

/**
 * Body of every error, as described by RFC 9457 (application/problem+json).
 *
 * @param title   short name of the HTTP status
 * @param code    stable identifier clients can test, unlike the texts
 * @param detail  what happened in this request
 * @param errors  problems by field, when the input is invalid
 * @param traceId identifier to find the request in logs and traces
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record Problem(
        String title,
        int status,
        String code,
        String detail,
        List<FieldError> errors,
        String traceId,
        OffsetDateTime timestamp
) {
    public static final String MEDIA_TYPE = "application/problem+json";

    public record FieldError(String field, String message) {
    }

    public static Problem of(int status, String detail) {
        return of(status, detail, null);
    }

    public static Problem of(int status, String detail, List<FieldError> errors) {
        String title = reason(status);
        String code = title.toLowerCase(Locale.ROOT).replaceAll("[^a-z]+", "_");
        return new Problem(title, status, code, detail, errors, currentTraceId(), OffsetDateTime.now());
    }

    private static String reason(int status) {
        Response.StatusType known = Response.Status.fromStatusCode(status);
        return known == null ? "Error" : known.getReasonPhrase();
    }

    static String currentTraceId() {
        SpanContext span = Span.current().getSpanContext();
        return span.isValid() ? span.getTraceId() : null;
    }
}
