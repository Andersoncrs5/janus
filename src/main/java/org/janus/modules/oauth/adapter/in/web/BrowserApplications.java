package org.janus.modules.oauth.adapter.in.web;

import io.quarkus.vertx.http.runtime.filters.Filters;
import io.quarkus.vertx.http.runtime.security.SecurityHandlerPriorities;
import io.vertx.core.MultiMap;
import io.vertx.core.http.HttpHeaders;
import io.vertx.core.http.HttpMethod;
import io.vertx.core.http.HttpServerRequest;
import io.vertx.ext.web.RoutingContext;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;

import java.util.Set;

/**
 * Lets applications that run in a browser use, from any site, what they need for a login (CORS). That is safe because
 * these endpoints never look at the cookies of the browser: who uses them shows a code, a token or nothing secret.
 */
@ApplicationScoped
public class BrowserApplications {

    private static final int BEFORE_CORS = SecurityHandlerPriorities.CORS + 1;
    private static final Set<String> PATHS = Set.of("/oauth2/token", "/oauth2/revoke", "/oauth2/userinfo",
            "/.well-known/openid-configuration", "/.well-known/oauth-authorization-server", "/.well-known/jwks.json");

    void register(@Observes Filters filters) {
        filters.register(BrowserApplications::welcome, BEFORE_CORS);
    }

    private static void welcome(RoutingContext context) {
        HttpServerRequest request = context.request();
        if (!PATHS.contains(context.normalizedPath()) || !request.headers().contains(HttpHeaders.ORIGIN)) {
            context.next();
            return;
        }
        // The sites that may use the API are another matter
        request.headers().remove(HttpHeaders.ORIGIN);
        MultiMap answer = context.response().headers();
        answer.set(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, "*");
        if (request.method() == HttpMethod.OPTIONS) {
            answer.set(HttpHeaders.ACCESS_CONTROL_ALLOW_METHODS, "GET, POST");
            answer.set(HttpHeaders.ACCESS_CONTROL_ALLOW_HEADERS,
                    "Authorization, Content-Type, traceparent, tracestate");
            answer.set(HttpHeaders.ACCESS_CONTROL_MAX_AGE, "3600");
            context.response().setStatusCode(204).end();
            return;
        }
        answer.set(HttpHeaders.ACCESS_CONTROL_EXPOSE_HEADERS,
                "RateLimit, RateLimit-Policy, Retry-After, WWW-Authenticate");
        context.next();
    }
}
