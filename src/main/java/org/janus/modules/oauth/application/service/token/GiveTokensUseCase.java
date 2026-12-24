package org.janus.modules.oauth.application.service.token;

import io.quarkus.arc.All;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import org.janus.modules.oauth.application.dto.client.AuthenticatedClient;
import org.janus.modules.oauth.application.dto.client.ClientAuthentication;
import org.janus.modules.oauth.application.dto.token.OAuthTokens;
import org.janus.modules.oauth.application.dto.token.TokenRequest;
import org.janus.modules.oauth.application.service.client.ClientAuthenticator;
import org.janus.modules.oauth.domain.client.GrantType;
import org.janus.modules.oauth.domain.error.OAuthError;
import org.janus.modules.oauth.port.in.token.IGiveTokensUseCase;
import org.janus.shared.domain.result.Result;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Function;
import java.util.stream.Collectors;

@ApplicationScoped
public class GiveTokensUseCase implements IGiveTokensUseCase {

    private final ClientAuthenticator authenticator;
    private final Map<GrantType, TokenGrant> grants;

    @Inject
    public GiveTokensUseCase(ClientAuthenticator authenticator, @All List<TokenGrant> grants) {
        this.authenticator = authenticator;
        this.grants = grants.stream().collect(Collectors.toMap(TokenGrant::type, Function.identity()));
    }

    @Override
    public Result<OAuthTokens> execute(TokenRequest request, ClientAuthentication authentication) {
        return authenticator.authenticate(authentication).flatMap(client -> give(client, request));
    }

    @Override
    public Set<GrantType> grantTypes() {
        return Collections.unmodifiableSet(new TreeSet<>(grants.keySet()));
    }

    private Result<OAuthTokens> give(AuthenticatedClient client, TokenRequest request) {
        if (request.grantType() == null) {
            return OAuthError.INVALID_REQUEST.because("The parameter grant_type is missing");
        }
        TokenGrant grant = GrantType.parse(request.grantType()).map(grants::get).orElse(null);
        if (grant == null) {
            return OAuthError.UNSUPPORTED_GRANT_TYPE.because("There is no such way to get tokens here");
        }
        if (!client.client().uses(grant.type())) {
            return OAuthError.UNAUTHORIZED_CLIENT.because("The application is not registered for this grant type");
        }
        return grant.give(client, request);
    }
}
