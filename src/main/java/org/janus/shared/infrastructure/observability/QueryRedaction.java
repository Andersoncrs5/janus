package org.janus.shared.infrastructure.observability;

import io.opentelemetry.context.Context;
import io.opentelemetry.sdk.trace.ReadWriteSpan;
import io.opentelemetry.sdk.trace.ReadableSpan;
import io.opentelemetry.sdk.trace.SpanProcessor;
import io.opentelemetry.semconv.UrlAttributes;
import jakarta.inject.Singleton;

import java.util.regex.Pattern;

/**
 * Addresses have secrets: the links that go by e-mail, the ID tokens of a logout, the state of an application. Traces only
 * say which parameters there were.
 */
@Singleton
public class QueryRedaction implements SpanProcessor {

    private static final Pattern VALUE = Pattern.compile("=[^&]*");

    @Override
    public void onStart(Context parent, ReadWriteSpan span) {
        String query = span.getAttribute(UrlAttributes.URL_QUERY);
        if (query != null) {
            span.setAttribute(UrlAttributes.URL_QUERY, VALUE.matcher(query).replaceAll("=REDACTED"));
        }
    }

    @Override
    public boolean isStartRequired() {
        return true;
    }

    @Override
    public void onEnd(ReadableSpan span) {
        // It is late to change anything
    }

    @Override
    public boolean isEndRequired() {
        return false;
    }
}
