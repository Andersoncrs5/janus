package org.janus.modules.oauth.application.service.token;

import jakarta.annotation.Nullable;
import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.authorization.port.in.permission.IFindActivePermissionsUseCase;
import org.janus.modules.keys.domain.token.TokenClaims;
import org.janus.modules.keys.domain.token.TokenType;
import org.janus.modules.keys.port.in.token.ITokenSigner;
import org.janus.modules.oauth.domain.client.GrantType;
import org.janus.modules.oauth.domain.entity.OAuthClientEntity;
import org.janus.modules.oauth.port.in.token.IAuthenticateApplicationUseCase;
import org.janus.modules.oauth.port.out.ClientSecretRepository;
import org.janus.modules.oauth.port.out.OAuthClientRepository;
import org.janus.shared.domain.security.Caller;
import org.janus.shared.infrastructure.properties.TokenProperties;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

@ApplicationScoped
@RequiredArgsConstructor
public class AuthenticateApplicationUseCase implements IAuthenticateApplicationUseCase {

    private final ITokenSigner tokenSigner;
    private final OAuthClientRepository clients;
    private final ClientSecretRepository secrets;
    private final IFindActivePermissionsUseCase findPermissions;
    private final TokenProperties properties;
    private final Clock clock;

    @Override
    public Optional<Caller> execute(String token) {
        return tokenSigner.verify(TokenType.ACCESS, properties.audience(), token)
                .filter(AuthenticateApplicationUseCase::isOfApplication)
                .flatMap(this::callerOf);
    }

    /**
     * An application may also have the token of a user, whose subject is the user.
     */
    private static boolean isOfApplication(Map<String, Object> claims) {
        return claims.get(TokenClaims.SUBJECT).equals(claims.get(TokenClaims.CLIENT_ID));
    }

    private Optional<Caller> callerOf(Map<String, Object> claims) {
        UUID secretId = UUID.fromString((String) claims.get(ClientCredentialsGrant.SECRET_ID));
        return clients.findByClientId((String) claims.get(TokenClaims.CLIENT_ID))
                .filter(this::mayActForItself)
                .filter(client -> secrets.isActive(secretId, OffsetDateTime.now(clock)))
                .map(client -> Caller.builder()
                        .type(Caller.Type.APPLICATION)
                        .credentialId(secretId)
                        .applicationId(client.getId())
                        .permissions(permissionsOf(client, (String) claims.get(TokenClaims.SCOPE)))
                        .build());
    }

    private boolean mayActForItself(OAuthClientEntity client) {
        return client.getIsActive()
                && client.uses(GrantType.CLIENT_CREDENTIALS)
                && client.getAudiences().contains(properties.audience());
    }

    private Set<String> permissionsOf(OAuthClientEntity client, @Nullable String scope) {
        Set<String> permissions = scope == null ? new HashSet<>() : new HashSet<>(List.of(scope.split(" ")));
        permissions.retainAll(client.getScopes());
        return findPermissions.execute(permissions);
    }
}
