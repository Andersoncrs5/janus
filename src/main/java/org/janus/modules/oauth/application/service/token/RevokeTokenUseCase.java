package org.janus.modules.oauth.application.service.token;

import jakarta.annotation.Nullable;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Event;
import lombok.RequiredArgsConstructor;
import org.janus.modules.oauth.application.dto.client.AuthenticatedClient;
import org.janus.modules.oauth.application.dto.token.IssuedToken;
import org.janus.modules.oauth.domain.entity.OAuthClientEntity;
import org.janus.modules.oauth.domain.error.OAuthError;
import org.janus.modules.oauth.domain.event.ApplicationClosed;
import org.janus.modules.oauth.domain.login.OAuthRefreshToken;
import org.janus.modules.oauth.domain.login.UserGrant;
import org.janus.modules.oauth.port.in.token.IRevokeTokenUseCase;
import org.janus.modules.oauth.port.out.UserGrantRepository;
import org.janus.shared.domain.event.DomainEvent;
import org.janus.shared.domain.result.Result;
import org.janus.shared.infrastructure.persistence.tx.ResultTransaction;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.UUID;

@ApplicationScoped
@RequiredArgsConstructor
public class RevokeTokenUseCase implements IRevokeTokenUseCase {

    private final TokenReader tokens;
    private final UserGrantRepository grants;
    private final Event<DomainEvent> events;
    private final Clock clock;

    @Override
    @ResultTransaction
    public Result<Void> execute(AuthenticatedClient client, @Nullable String token) {
        if (token == null) {
            return OAuthError.INVALID_REQUEST.because("The parameter token is missing");
        }
        return switch (tokens.read(token).orElse(null)) {
            case null -> Result.ok();
            case IssuedToken.Refresh(OAuthRefreshToken refreshToken) -> end(client.client(), refreshToken.grantId());
            case IssuedToken.OfUser(UUID grantId, _) -> end(client.client(), grantId);
            case IssuedToken.OfApplication _ -> OAuthError.UNSUPPORTED_TOKEN_TYPE.because(
                    "The token of an application for itself works until it expires, or its secret goes away");
        };
    }

    private Result<Void> end(OAuthClientEntity client, UUID grantId) {
        UserGrant grant = grants.findActive(grantId, OffsetDateTime.now(clock)).orElse(null);
        if (grant != null && !grant.clientId().equals(client.getId())) {
            return OAuthError.INVALID_GRANT.because("The token is of another application");
        }
        if (grant != null && grants.revoke(grantId).isPresent()) {
            events.fire(new ApplicationClosed(grant.userId(), client.getClientId()));
        }
        return Result.ok();
    }
}
