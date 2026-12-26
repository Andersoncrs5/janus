package org.janus.shared.infrastructure.web;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.opentelemetry.api.trace.Span;
import io.opentelemetry.api.trace.SpanContext;
import jakarta.ws.rs.core.Response;
import org.janus.shared.domain.result.FieldError;
import org.janus.shared.domain.result.Result;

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
@JsonInclude(JsonInclude.Include.NON_EMPTY)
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
    public static final String INVALID_TOKEN = "invalid_token";
    public static final String STEP_UP_REQUIRED = "insufficient_user_authentication";

    public static Problem of(int status, String detail) {
        return of(status, detail, null, List.of());
    }

    public static Problem of(Result<?> failure) {
        return of(failure.getStatus(), failure.getError(), failure.getCode(), failure.getFieldErrors());
    }

    /**
     * @param code   {@code null} when the status says enough
     * @param errors empty when the problem is not about fields
     */
    public static Problem of(int status, String detail, String code, List<FieldError> errors) {
        String title = reason(status);
        String name = code == null ? title.toLowerCase(Locale.ROOT).replaceAll("[^a-z]+", "_") : code;
        return new Problem(title, status, name, detail, errors, currentTraceId(), OffsetDateTime.now());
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
