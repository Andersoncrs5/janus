package org.janus.modules.access.adapter.in.web;

import io.quarkus.vertx.http.runtime.filters.Filters;
import io.quarkus.vertx.http.runtime.security.SecurityHandlerPriorities;
import io.vertx.core.http.HttpHeaders;
import io.vertx.ext.web.RoutingContext;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;

/**
 * Lets a gateway repeat where the page that makes a request is from. What is right for the application behind the
 * gateway is no site that uses the API of Janus, and nobody can read the answer there.
 */
@ApplicationScoped
public class GatewayRequests {

    private static final int BEFORE_CORS = SecurityHandlerPriorities.CORS + 1;

    void register(@Observes Filters filters) {
        filters.register(GatewayRequests::accept, BEFORE_CORS);
    }

    private static void accept(RoutingContext context) {
        if ("/v1/access/verify".equals(context.normalizedPath())) {
            context.request().headers().remove(HttpHeaders.ORIGIN);
        }
        context.next();
    }
}
