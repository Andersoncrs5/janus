package org.janus.shared.infrastructure.web;

import io.quarkus.arc.Arc;
import io.quarkus.vertx.http.runtime.CurrentVertxRequest;
import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.shared.domain.client.Provenance;
import org.janus.shared.infrastructure.security.access.RequestCaller;

@ApplicationScoped
@RequiredArgsConstructor
public class CurrentProvenance {

    private final CurrentVertxRequest currentRequest;
    private final CurrentClient currentClient;
    private final RequestCaller requestCaller;

    public Provenance get() {
        boolean isRequest = Arc.container().requestContext().isActive() && currentRequest.getCurrent() != null;
        return isRequest
                ? new Provenance(requestCaller.getCaller(), currentClient.info(), Problem.currentTraceId())
                : new Provenance(null, null, Problem.currentTraceId());
    }
}
