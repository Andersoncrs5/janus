package org.janus.modules.oauth.application.service.token;

import io.quarkus.arc.All;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import org.janus.modules.oauth.application.dto.client.AuthenticatedClient;
import org.janus.modules.oauth.application.dto.token.OAuthTokens;
import org.janus.modules.oauth.application.dto.token.TokenRequest;
import org.janus.modules.oauth.domain.client.GrantType;
import org.janus.modules.oauth.domain.error.OAuthError;
import org.janus.modules.oauth.port.in.token.IGiveTokensUseCase;
import org.janus.shared.domain.enums.EnumValue;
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

    private final Map<GrantType, TokenGrant> grants;

    @Inject
    public GiveTokensUseCase(@All List<TokenGrant> grants) {
        this.grants = grants.stream().collect(Collectors.toMap(TokenGrant::type, Function.identity()));
    }

    @Override
    public Set<GrantType> grantTypes() {
        return Collections.unmodifiableSet(new TreeSet<>(grants.keySet()));
    }

    @Override
    public Result<OAuthTokens> execute(AuthenticatedClient client, TokenRequest request) {
        if (request.grantType() == null) {
            return OAuthError.INVALID_REQUEST.because("The parameter grant_type is missing");
        }
        TokenGrant grant = EnumValue.find(GrantType.class, request.grantType()).map(grants::get).orElse(null);
        if (grant == null) {
            return OAuthError.UNSUPPORTED_GRANT_TYPE.because("There is no such way to get tokens here");
        }
        if (!client.client().uses(grant.type())) {
            return OAuthError.UNAUTHORIZED_CLIENT.because("The application is not registered for this grant type");
        }
        return grant.give(client, request);
    }
}
