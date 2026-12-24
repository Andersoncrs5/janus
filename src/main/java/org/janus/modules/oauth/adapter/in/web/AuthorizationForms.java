package org.janus.modules.oauth.adapter.in.web;

import io.quarkus.vertx.http.runtime.filters.Filters;
import io.quarkus.vertx.http.runtime.security.SecurityHandlerPriorities;
import io.vertx.core.http.HttpHeaders;
import io.vertx.ext.web.RoutingContext;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;

/**
 * Lets the page of any application send a user to log in with a form. Without this only the sites that use the API
 * could, because the browser says where the form comes from.
 */
@ApplicationScoped
public class AuthorizationForms {

    private static final int BEFORE_CORS = SecurityHandlerPriorities.CORS + 1;

    void register(@Observes Filters filters) {
        filters.register(AuthorizationForms::accept, BEFORE_CORS);
    }

    private static void accept(RoutingContext context) {
        if (context.normalizedPath().equals("/oauth2/authorize")) {
            context.request().headers().remove(HttpHeaders.ORIGIN);
        }
        context.next();
    }
}
