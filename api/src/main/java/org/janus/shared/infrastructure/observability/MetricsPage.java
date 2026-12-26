package org.janus.shared.infrastructure.observability;

import io.micrometer.prometheus.PrometheusMeterRegistry;
import io.prometheus.client.exporter.common.TextFormat;
import io.quarkus.vertx.http.ManagementInterface;
import io.vertx.core.http.HttpHeaders;
import io.vertx.ext.web.RoutingContext;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;
import lombok.RequiredArgsConstructor;

/**
 * The metrics, in the format that the reader asks for. Prometheus gets the one with the traces of single requests, which
 * the page of the framework does not give it, because Prometheus says more about the format than the framework expects.
 */
@ApplicationScoped
@RequiredArgsConstructor
public class MetricsPage {

    private static final String PATH = "/q/metrics";

    private final PrometheusMeterRegistry meters;

    void route(@Observes ManagementInterface operators) {
        operators.router().get(PATH).order(-1).blockingHandler(this::answer);
    }

    private void answer(RoutingContext request) {
        String format = TextFormat.chooseContentType(request.request().getHeader(HttpHeaders.ACCEPT));
        request.response().putHeader(HttpHeaders.CONTENT_TYPE, format).end(meters.scrape(format));
    }
}
