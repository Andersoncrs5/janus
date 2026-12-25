package org.janus.shared.infrastructure.web;

import io.quarkus.arc.Arc;
import io.quarkus.vertx.http.runtime.CurrentVertxRequest;
import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.shared.domain.client.ClientInfo;
import org.janus.shared.domain.client.Provenance;
import org.janus.shared.infrastructure.security.access.RequestCaller;

@ApplicationScoped
@RequiredArgsConstructor
public class CurrentProvenance {

    private final CurrentVertxRequest currentRequest;
    private final CurrentClient currentClient;
    private final RequestCaller requestCaller;

    public Provenance get() {
        if (!Arc.container().requestContext().isActive()) {
            return new Provenance(null, null, Problem.currentTraceId());
        }
        // A command that comes through Kafka has a caller, but no HTTP request
        ClientInfo client = currentRequest.getCurrent() == null ? null : currentClient.info();
        return new Provenance(requestCaller.getCaller(), client, Problem.currentTraceId());
    }
}
