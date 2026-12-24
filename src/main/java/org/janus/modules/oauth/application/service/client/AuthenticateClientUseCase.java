package org.janus.modules.oauth.application.service.client;

import jakarta.annotation.Nullable;
import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.oauth.application.dto.client.AuthenticatedClient;
import org.janus.modules.oauth.application.dto.client.ClientAuthentication;
import org.janus.modules.oauth.domain.client.ClientSecret;
import org.janus.modules.oauth.domain.entity.ClientSecretEntity;
import org.janus.modules.oauth.domain.entity.OAuthClientEntity;
import org.janus.modules.oauth.domain.error.OAuthError;
import org.janus.modules.oauth.port.in.client.IAuthenticateClientUseCase;
import org.janus.modules.oauth.port.out.ClientSecretRepository;
import org.janus.modules.oauth.port.out.OAuthClientRepository;
import org.janus.shared.domain.result.Result;

import java.time.Clock;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.Optional;

@ApplicationScoped
@RequiredArgsConstructor
public class AuthenticateClientUseCase implements IAuthenticateClientUseCase {

    /**
     * An application may ask for many tokens, and nobody needs to know the exact second of the last one.
     */
    private static final Duration RECORD_USE_EVERY = Duration.ofMinutes(1);

    private final OAuthClientRepository clients;
    private final ClientSecretRepository secrets;
    private final Clock clock;

    @Override
    public Result<AuthenticatedClient> execute(ClientAuthentication authentication) {
        return clients.findByClientId(authentication.clientId())
                .filter(OAuthClientEntity::getIsActive)
                .flatMap(client -> client.isPublic()
                        ? withoutSecret(client, authentication.secret())
                        : withSecret(client, authentication.secret()))
                .map(Result::ok)
                .orElseGet(() -> OAuthError.INVALID_CLIENT.because(
                        "The application is unknown, is turned off, or did not prove who it is"));
    }

    private static Optional<AuthenticatedClient> withoutSecret(OAuthClientEntity client, @Nullable String secret) {
        return secret == null ? Optional.of(new AuthenticatedClient(client, null)) : Optional.empty();
    }

    private Optional<AuthenticatedClient> withSecret(OAuthClientEntity client, @Nullable String text) {
        OffsetDateTime now = OffsetDateTime.now(clock);
        return Optional.ofNullable(text)
                .flatMap(ClientSecret::parse)
                .flatMap(secret -> secrets.findActive(secret.hash(), now))
                .filter(secret -> secret.getClient().equals(client.getId()))
                .map(secret -> {
                    recordUse(secret, now);
                    return new AuthenticatedClient(client, secret.getId());
                });
    }

    private void recordUse(ClientSecretEntity secret, OffsetDateTime now) {
        OffsetDateTime lastUse = secret.getLastUsedAt();
        if (lastUse == null || !lastUse.isAfter(now.minus(RECORD_USE_EVERY))) {
            secrets.recordUse(secret.getId(), now);
        }
    }
}
