package org.janus.shared.infrastructure.observability;

import io.opentelemetry.api.common.Attributes;
import io.opentelemetry.api.trace.Span;
import io.opentelemetry.api.trace.SpanContext;
import io.opentelemetry.api.trace.SpanKind;
import io.opentelemetry.api.trace.TraceFlags;
import io.opentelemetry.api.trace.TraceState;
import io.opentelemetry.context.Context;
import io.opentelemetry.sdk.trace.samplers.SamplingDecision;
import org.janus.shared.infrastructure.properties.TelemetryProperties;
import org.janus.support.ConfigMappings;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

@Tag("unit")
@DisplayName("Request sampler")
class RequestSamplerTest {

    private static final String TRACE = "ffffffffffffffffffffffffffffffff";

    private static SamplingDecision decide(double ratio, Context parent, SpanKind kind) {
        RequestSampler sampler = new RequestSampler(ConfigMappings.of(
                TelemetryProperties.class, Map.of("janus.telemetry.traced-requests", String.valueOf(ratio))));
        return sampler.shouldSample(parent, TRACE, "GET /account", kind, Attributes.empty(), List.of()).getDecision();
    }

    private static Context inTrace(TraceFlags flags) {
        return Context.root().with(Span.wrap(
                SpanContext.createFromRemoteParent(TRACE, "ffffffffffffffff", flags, TraceState.getDefault())));
    }

    @Test
    @DisplayName("takes as many requests as the operator wants")
    void requests() {
        assertThat(decide(1, Context.root(), SpanKind.SERVER)).isEqualTo(SamplingDecision.RECORD_AND_SAMPLE);
        assertThat(decide(0, Context.root(), SpanKind.SERVER)).isEqualTo(SamplingDecision.DROP);
    }

    @Test
    @DisplayName("does the same as who called")
    void sameAsParent() {
        assertThat(decide(0, inTrace(TraceFlags.getSampled()), SpanKind.CLIENT))
                .isEqualTo(SamplingDecision.RECORD_AND_SAMPLE);
        assertThat(decide(1, inTrace(TraceFlags.getDefault()), SpanKind.CLIENT)).isEqualTo(SamplingDecision.DROP);
    }

    @Test
    @DisplayName("leaves out what the jobs ask the database every second")
    void jobs() {
        assertThat(decide(1, Context.root(), SpanKind.CLIENT)).isEqualTo(SamplingDecision.DROP);
    }
}
