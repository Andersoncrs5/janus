package org.janus.shared.infrastructure.web;

import io.quarkus.vertx.http.runtime.filters.Filters;
import io.vertx.core.MultiMap;
import io.vertx.ext.web.RoutingContext;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;

import java.util.Map;

/**
 * Says what a browser may do with an answer, which is nothing but read it. An answer that needs more, such as a page,
 * says so itself. The tools of the developers, under {@code /q}, are pages of others.
 */
@ApplicationScoped
public class BrowserHeaders {

    private static final int FIRST = Integer.MAX_VALUE;
    private static final Map<String, String> EVERYWHERE = Map.of(
            "X-Content-Type-Options", "nosniff",
            "X-Frame-Options", "DENY",
            "Content-Security-Policy", "default-src 'none'; frame-ancestors 'none'",
            "Referrer-Policy", "no-referrer",
            "Strict-Transport-Security", "max-age=31536000; includeSubDomains");

    void register(@Observes Filters filters) {
        filters.register(BrowserHeaders::protect, FIRST);
    }

    private static void protect(RoutingContext context) {
        String path = context.normalizedPath();
        if (!path.startsWith("/q/")) {
            context.addHeadersEndHandler(end -> {
                MultiMap headers = context.response().headers();
                EVERYWHERE.forEach((name, value) -> addTo(headers, name, value));
                if (path.startsWith("/v1/") || path.startsWith("/scim/")) {
                    addTo(headers, "Cache-Control", "no-store");
                }
            });
        }
        context.next();
    }

    private static void addTo(MultiMap headers, String name, String value) {
        if (!headers.contains(name)) {
            headers.set(name, value);
        }
    }
}
