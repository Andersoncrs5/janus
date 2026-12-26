package org.janus.modules.oauth.application.service.token;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.authorization.port.in.permission.IFindActivePermissionsUseCase;
import org.janus.modules.keys.domain.token.TokenClaims;
import org.janus.modules.oauth.application.dto.token.ActiveApplication;
import org.janus.modules.oauth.domain.client.GrantType;
import org.janus.modules.oauth.domain.entity.OAuthClientEntity;
import org.janus.modules.oauth.port.out.ClientSecretRepository;
import org.janus.modules.oauth.port.out.OAuthClientRepository;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Finds the application that has a token to act for itself. The token says what was true when it was given, and since
 * then somebody may have changed the application.
 */
@ApplicationScoped
@RequiredArgsConstructor
public class ActiveApplications {

    private final OAuthClientRepository clients;
    private final ClientSecretRepository secrets;
    private final IFindActivePermissionsUseCase findPermissions;
    private final AudiencePolicy audiences;
    private final Clock clock;

    /**
     * @param claims of a token of {@link ClientCredentialsGrant}, after somebody checked the signature
     */
    public Optional<ActiveApplication> find(Map<String, Object> claims) {
        UUID secretId = UUID.fromString((String) claims.get(ClientCredentialsGrant.SECRET_ID));
        return clients.findByClientId((String) claims.get(TokenClaims.CLIENT_ID))
                .filter(OAuthClientEntity::getIsActive)
                .filter(client -> client.uses(GrantType.CLIENT_CREDENTIALS))
                .filter(client -> audiences.allows(client, TokenClaims.audiencesOf(claims)))
                .filter(client -> secrets.isActive(secretId, OffsetDateTime.now(clock)))
                .map(client -> new ActiveApplication(client, secretId, scopesOf(client, claims)));
    }

    private Set<String> scopesOf(OAuthClientEntity client, Map<String, Object> claims) {
        Set<String> scopes = new HashSet<>(TokenClaims.scopesOf(claims));
        scopes.retainAll(client.getScopes());
        return findPermissions.execute(scopes);
    }
}
