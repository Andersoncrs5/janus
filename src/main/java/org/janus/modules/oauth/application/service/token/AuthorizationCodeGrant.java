package org.janus.modules.oauth.application.service.token;

import jakarta.annotation.Nullable;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Event;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.janus.modules.authentication.application.dto.auth.OpenedSession;
import org.janus.modules.authentication.port.in.session.IResumeSessionUseCase;
import org.janus.modules.oauth.application.dto.client.AuthenticatedClient;
import org.janus.modules.oauth.application.dto.token.OAuthTokens;
import org.janus.modules.oauth.application.dto.token.TokenRequest;
import org.janus.modules.oauth.domain.client.GrantType;
import org.janus.modules.oauth.domain.entity.OAuthClientEntity;
import org.janus.modules.oauth.domain.error.OAuthError;
import org.janus.modules.oauth.domain.event.ApplicationTokenReused;
import org.janus.modules.oauth.domain.login.AuthorizationCode;
import org.janus.modules.oauth.domain.login.UsedCode;
import org.janus.modules.oauth.domain.login.UserGrant;
import org.janus.modules.oauth.port.out.AuthorizationCodeRepository;
import org.janus.modules.oauth.port.out.OAuthClientRepository;
import org.janus.modules.oauth.port.out.UserGrantRepository;
import org.janus.shared.domain.event.DomainEvent;
import org.janus.shared.domain.result.Result;
import org.janus.shared.domain.security.SecretTokens;

import java.time.Clock;
import java.time.OffsetDateTime;

/**
 * Gives an application the tokens of a user who logged in, for the code that the browser took to it (RFC 6749, section
 * 4.1.3).
 */
@ApplicationScoped
@RequiredArgsConstructor
public class AuthorizationCodeGrant implements TokenGrant {

    private final AuthorizationCodeRepository codes;
    private final UserGrantRepository grants;
    private final OAuthClientRepository clients;
    private final IResumeSessionUseCase sessions;
    private final AudiencePolicy audiences;
    private final UserTokenIssuer tokens;
    private final Event<DomainEvent> events;
    private final Clock clock;

    @Override
    public GrantType type() {
        return GrantType.AUTHORIZATION_CODE;
    }

    /**
     * Uses up the code even when something is wrong, so the failure must not undo it. The row of the code stays locked
     * until the end: who comes at the same time waits to know that they are the second.
     */
    @Override
    @Transactional
    public Result<OAuthTokens> give(AuthenticatedClient authenticated, TokenRequest request) {
        if (request.code() == null) {
            return OAuthError.INVALID_REQUEST.because("The parameter code is missing");
        }
        UsedCode used = codes.use(SecretTokens.hash(request.code())).orElse(null);
        if (used != null && used.uses() > 1) {
            endTokensOf(used.code());
        }
        OAuthClientEntity client = authenticated.client();
        OffsetDateTime now = OffsetDateTime.now(clock);
        if (used == null || used.uses() > 1
                || !used.code().clientId().equals(client.getId()) || !used.code().expiresAt().isAfter(now)) {
            return refuse("The code is wrong or too old, or somebody used it before");
        }
        return give(client, used.code(), request, now);
    }

    private Result<OAuthTokens> give(
            OAuthClientEntity client, AuthorizationCode code, TokenRequest request, OffsetDateTime now) {
        if (!isRightAddress(code, request.redirectUri())) {
            return refuse("The redirect_uri is not the one of the login");
        }
        if (!isRightVerifier(code, request.codeVerifier())) {
            return refuse("The code_verifier is not the one of the login");
        }
        OpenedSession opened = sessions.find(code.sessionId()).orElse(null);
        if (opened == null) {
            return refuse("The user logged out");
        }
        return audiences.audienceOf(client, code.resource(), request.resource()).map(audience -> {
            UserGrant grant = UserGrant.builder()
                    .id(code.id())
                    .clientId(client.getId())
                    .userId(opened.user().getId())
                    .sessionId(code.sessionId())
                    .scopes(code.scopes())
                    .resource(code.resource())
                    .authentication(opened.session().getAuthentication())
                    .lastUsedAt(now)
                    .expiresAt(opened.session().getExpiresAt())
                    .build();
            grants.insert(grant);
            return tokens.issue(client, grant, opened.user(), audience, code.nonce());
        });
    }

    /**
     * The applications of OAuth 2.1 do not send the address again, because the challenge protects the code.
     */
    private static boolean isRightAddress(AuthorizationCode code, @Nullable String redirectUri) {
        return redirectUri == null ? code.challenge() != null : redirectUri.equals(code.redirectUri());
    }

    /**
     * A verifier for a code without a challenge means that somebody took the challenge out of the request (RFC 9700,
     * section 4.8.2).
     */
    private static boolean isRightVerifier(AuthorizationCode code, @Nullable String verifier) {
        return code.challenge() == null ? verifier == null : code.challenge().isAnsweredBy(verifier);
    }

    private void endTokensOf(AuthorizationCode code) {
        grants.revoke(code.id()).ifPresent(grant -> {
            String clientId = clients.findById(grant.clientId()).orElseThrow().getClientId();
            events.fire(new ApplicationTokenReused(grant.userId(), clientId, grant.id()));
        });
    }

    private static Result<OAuthTokens> refuse(String reason) {
        return OAuthError.INVALID_GRANT.because(reason);
    }
}
