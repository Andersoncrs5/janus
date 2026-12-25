package org.janus.modules.apikey.adapter.in.security;

import io.quarkus.security.identity.IdentityProviderManager;
import io.quarkus.security.identity.SecurityIdentity;
import io.quarkus.security.identity.request.AuthenticationRequest;
import io.quarkus.vertx.http.runtime.security.ChallengeData;
import io.quarkus.vertx.http.runtime.security.HttpAuthenticationMechanism;
import io.quarkus.vertx.http.runtime.security.HttpCredentialTransport;
import io.smallrye.mutiny.Uni;
import io.vertx.core.http.HttpServerRequest;
import io.vertx.ext.web.RoutingContext;
import jakarta.annotation.Nullable;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.ws.rs.core.HttpHeaders;
import org.janus.modules.apikey.domain.key.ApiKeySecret;
import org.janus.shared.infrastructure.security.access.BearerToken;
import org.janus.shared.infrastructure.web.CurrentClient;

import java.util.Set;

/**
 * Takes the key of a program from the {@code X-API-Key} header. When the request has an access token too, nobody looks at
 * the key.
 */
@ApplicationScoped
public class ApiKeyAuthenticationMechanism implements HttpAuthenticationMechanism {

    private static final String HEADER = "X-API-Key";

    @Override
    public Uni<SecurityIdentity> authenticate(RoutingContext context, IdentityProviderManager identityProviders) {
        HttpServerRequest request = context.request();
        String key = keyIn(request);
        return key == null
                ? Uni.createFrom().nullItem()
                : identityProviders.authenticate(
                        new ApiKeyAuthenticationRequest(key.strip(), CurrentClient.infoOf(request)));
    }

    /**
     * Some systems only know how to send a bearer token. In a key, this is where it says that it is one.
     */
    private static @Nullable String keyIn(HttpServerRequest request) {
        String token = BearerToken.in(request.getHeader(HttpHeaders.AUTHORIZATION));
        if (token == null) {
            return request.getHeader(HEADER);
        }
        return ApiKeySecret.looksLikeOne(token) ? token : null;
    }

    /**
     * No scheme of {@code WWW-Authenticate} describes a header like this one, so only the access token is there.
     */
    @Override
    public Uni<ChallengeData> getChallenge(RoutingContext context) {
        return Uni.createFrom().nullItem();
    }

    @Override
    public Set<Class<? extends AuthenticationRequest>> getCredentialTypes() {
        return Set.of(ApiKeyAuthenticationRequest.class);
    }

    @Override
    public Uni<HttpCredentialTransport> getCredentialTransport(RoutingContext context) {
        return Uni.createFrom().item(new HttpCredentialTransport(HttpCredentialTransport.Type.OTHER_HEADER, HEADER));
    }

    @Override
    public int getPriority() {
        return DEFAULT_PRIORITY + 1;
    }
}
