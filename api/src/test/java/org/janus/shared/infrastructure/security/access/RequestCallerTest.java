package org.janus.shared.infrastructure.security.access;

import io.opentelemetry.api.common.AttributeKey;
import io.opentelemetry.api.common.Attributes;
import io.opentelemetry.api.trace.Span;
import io.opentelemetry.api.trace.Tracer;
import io.opentelemetry.context.Scope;
import io.opentelemetry.sdk.trace.SdkTracerProvider;
import org.janus.shared.domain.security.Caller;
import org.janus.support.RecordedSpans;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@Tag("unit")
@DisplayName("RequestCaller")
class RequestCallerTest {

    private final RecordedSpans spans = new RecordedSpans();
    private final Tracer tracer = SdkTracerProvider.builder().addSpanProcessor(spans).build().get("test");
    private final RequestCaller requestCaller = new RequestCaller();
    private final Caller ana = Caller.builder()
            .type(Caller.Type.API_KEY).userId(UUID.randomUUID()).credentialId(UUID.randomUUID()).build();

    @AfterEach
    void clear() {
        MDC.clear();
    }

    @Test
    @DisplayName("is in every line of the log from then on")
    void log() {
        requestCaller.setCaller(ana);

        assertThat(MDC.get("actor")).isEqualTo("API_KEY:" + ana.userId());
        assertThat(MDC.get("credentialId")).isEqualTo(ana.credentialId().toString());
    }

    @Test
    @DisplayName("leaves the log when the next message in the same thread comes from nobody")
    void nobody() {
        requestCaller.setCaller(ana);

        requestCaller.setCaller(null);

        assertThat(requestCaller.getCaller()).isNull();
        assertThat(MDC.get("actor")).isNull();
        assertThat(MDC.get("credentialId")).isNull();
    }

    @Test
    @DisplayName("is in the trace")
    void trace() {
        Span span = tracer.spanBuilder("a request").startSpan();
        try (Scope _ = span.makeCurrent()) {
            requestCaller.setCaller(ana);
        }
        span.end();

        Attributes attributes = spans.find(recorded -> recorded.getName().equals("a request")).getAttributes();
        assertThat(attributes.get(AttributeKey.stringKey("enduser.id"))).isEqualTo(ana.userId().toString());
        assertThat(attributes.get(AttributeKey.stringKey("janus.actor.type"))).isEqualTo("API_KEY");
    }

    @Test
    @DisplayName("is the operator, in the log and in the trace, when one acts as the user")
    void operator() {
        UUID operator = UUID.randomUUID();
        Caller acting = Caller.builder().type(Caller.Type.SESSION)
                .userId(ana.userId()).operatorId(operator).credentialId(UUID.randomUUID()).build();
        Span span = tracer.spanBuilder("help").startSpan();
        try (Scope _ = span.makeCurrent()) {
            requestCaller.setCaller(acting);
        }
        span.end();

        assertThat(MDC.get("actor")).isEqualTo("OPERATOR:" + operator + " as USER:" + ana.userId());
        Attributes attributes = spans.find(recorded -> recorded.getName().equals("help")).getAttributes();
        assertThat(attributes.get(AttributeKey.stringKey("enduser.id"))).isEqualTo(operator.toString());
        assertThat(attributes.get(AttributeKey.stringKey("janus.actor.acting_as"))).isEqualTo(ana.userId().toString());
    }
}
