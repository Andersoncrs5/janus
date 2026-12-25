package org.janus.shared.infrastructure.observability;

import io.opentelemetry.api.trace.Span;
import io.opentelemetry.api.trace.SpanContext;
import io.opentelemetry.api.trace.propagation.W3CTraceContextPropagator;
import io.opentelemetry.context.Context;
import io.opentelemetry.context.Scope;
import io.opentelemetry.context.propagation.TextMapGetter;
import jakarta.annotation.Nullable;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The trace of a request, which goes on when something that the request caused has waited in a queue. It is kept as in
 * the W3C trace context.
 */
public final class RequestTrace {

    private static final String TRACEPARENT = "traceparent";

    private static final TextMapGetter<String> GETTER = new TextMapGetter<>() {
        @Override
        public Iterable<String> keys(String traceparent) {
            return List.of(TRACEPARENT);
        }

        @Override
        public @Nullable String get(@Nullable String traceparent, String key) {
            return TRACEPARENT.equals(key) ? traceparent : null;
        }
    };

    private RequestTrace() {
    }

    /**
     * @return {@code null} when there is no trace now
     */
    public static @Nullable String current() {
        Map<String, String> carrier = new HashMap<>();
        W3CTraceContextPropagator.getInstance().inject(Context.current(), carrier, Map::put);
        return carrier.get(TRACEPARENT);
    }

    /**
     * @return what finds the trace in the logs and in the audit log, {@code null} when there is none
     */
    public static @Nullable String idOf(@Nullable String traceparent) {
        SpanContext span = Span.fromContext(of(traceparent)).getSpanContext();
        return span.isValid() ? span.getTraceId() : null;
    }

    public static Context of(@Nullable String traceparent) {
        return W3CTraceContextPropagator.getInstance().extract(Context.root(), traceparent, GETTER);
    }

    /**
     * Goes on with the trace in this thread, until the scope is closed.
     */
    public static Scope resume(@Nullable String traceparent) {
        return of(traceparent).makeCurrent();
    }
}
