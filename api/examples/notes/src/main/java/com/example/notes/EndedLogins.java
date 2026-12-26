package com.example.notes;

import io.quarkus.oidc.IdToken;
import io.quarkus.oidc.OidcSession;
import io.quarkus.oidc.SecurityEvent;
import io.quarkus.oidc.runtime.TokenVerificationResult;
import io.smallrye.mutiny.Uni;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;
import jakarta.inject.Inject;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.UriInfo;
import org.eclipse.microprofile.jwt.JsonWebToken;
import org.jboss.resteasy.reactive.server.ServerRequestFilter;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Lets nobody go on whose login Janus ended.
 *
 * <p>Quarkus checks what Janus sends to {@code /logged-out}, but it forgets all of it when anybody logs in (3.40). So
 * the application remembers it. With more than one instance this belongs in a database that all of them use.
 */
@ApplicationScoped
public class EndedLogins {

    /**
     * After this time the tokens of the login are over, and Janus gives no new ones.
     */
    private static final Duration UNTIL_TOKENS_ARE_OVER = Duration.ofMinutes(20);

    private final Map<String, Instant> ended = new ConcurrentHashMap<>();

    @Inject
    @IdToken
    JsonWebToken login;

    @Inject
    OidcSession session;

    void hear(@Observes SecurityEvent event) {
        if (event.getEventType() == SecurityEvent.Type.OIDC_BACKCHANNEL_LOGOUT_INITIATED) {
            TokenVerificationResult token = (TokenVerificationResult) event.getEventProperties().get("logout_token");
            end(token.localVerificationResult().getString("sid"));
        }
    }

    void end(String sid) {
        ended.values().removeIf(Instant.now().minus(UNTIL_TOKENS_ARE_OVER)::isAfter);
        ended.put(sid, Instant.now());
    }

    @ServerRequestFilter
    public Uni<Response> check(UriInfo request) {
        String sid = login.getClaim("sid");
        if (sid == null || !ended.containsKey(sid)) {
            return Uni.createFrom().nullItem();
        }
        return session.logout().replaceWith(() -> Response.seeOther(request.getRequestUri()).build());
    }
}
