package org.janus.shared.infrastructure.observability;

import io.opentelemetry.api.common.Attributes;
import io.opentelemetry.api.trace.Span;
import io.opentelemetry.api.trace.SpanKind;
import io.opentelemetry.context.Context;
import io.opentelemetry.sdk.trace.data.LinkData;
import io.opentelemetry.sdk.trace.samplers.Sampler;
import io.opentelemetry.sdk.trace.samplers.SamplingResult;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.janus.shared.infrastructure.properties.TelemetryProperties;

import java.util.List;

/**
 * Which traces are told to the collector: a part of the requests, and all that somebody else already follows. What the
 * jobs ask the database every second belongs to no request, and would only be in the way.
 */
@Singleton
public class RequestSampler implements Sampler {

    private final Sampler requests;

    @Inject
    public RequestSampler(TelemetryProperties properties) {
        requests = Sampler.parentBased(Sampler.traceIdRatioBased(properties.tracedRequests()));
    }

    @Override
    public SamplingResult shouldSample(Context parent, String traceId, String name, SpanKind kind,
                                       Attributes attributes, List<LinkData> links) {
        if (kind == SpanKind.CLIENT && !Span.fromContext(parent).getSpanContext().isValid()) {
            return SamplingResult.drop();
        }
        return requests.shouldSample(parent, traceId, name, kind, attributes, links);
    }

    @Override
    public String getDescription() {
        return "RequestSampler{" + requests.getDescription() + "}";
    }
}
