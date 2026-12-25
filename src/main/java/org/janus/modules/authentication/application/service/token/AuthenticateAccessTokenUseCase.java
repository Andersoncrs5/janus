package org.janus.modules.authentication.application.service.token;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.authentication.application.dto.session.SessionAccess;
import org.janus.modules.authentication.domain.entity.SessionEntity;
import org.janus.modules.authentication.port.in.token.IAuthenticateAccessTokenUseCase;
import org.janus.modules.authentication.port.in.token.IResolveSessionAccessUseCase;
import org.janus.modules.authentication.port.out.SessionRepository;
import org.janus.modules.authorization.port.in.access.IResolveUserAccessUseCase;
import org.janus.modules.keys.domain.token.TokenClaims;
import org.janus.modules.keys.domain.token.TokenType;
import org.janus.modules.keys.port.in.token.ISignTokensUseCase;
import org.janus.shared.domain.security.Caller;
import org.janus.shared.infrastructure.properties.TokenProperties;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@ApplicationScoped
@RequiredArgsConstructor
public class AuthenticateAccessTokenUseCase implements IAuthenticateAccessTokenUseCase {

    private static final String IMPERSONATE = "users:impersonate";

    private final ISignTokensUseCase tokenSigner;
    private final SessionRepository sessions;
    private final IResolveSessionAccessUseCase resolveAccess;
    private final IResolveUserAccessUseCase resolveUserAccess;
    private final TokenProperties properties;
    private final Clock clock;

    @Override
    public Optional<Caller> execute(String token) {
        return tokenSigner.verify(TokenType.ACCESS, properties.audience(), token)
                .filter(claims -> !claims.containsKey(TokenClaims.CLIENT_ID))
                .flatMap(this::callerOf);
    }

    private Optional<Caller> callerOf(Map<String, Object> claims) {
        UUID userId = UUID.fromString((String) claims.get(TokenClaims.SUBJECT));
        UUID sessionId = UUID.fromString((String) claims.get(TokenClaims.SESSION_ID));
        return sessions.findActive(sessionId, userId, OffsetDateTime.now(clock))
                .filter(this::isStillAllowed)
                .map(session -> callerIn(session, userId, TokenClaims.expirationOf(claims)));
    }

    private Caller callerIn(SessionEntity session, UUID userId, OffsetDateTime expiresAt) {
        SessionAccess access = resolveAccess.execute(userId, session.getAuthentication());
        return Caller.builder()
                .type(Caller.Type.SESSION)
                .credentialId(session.getId())
                .userId(userId)
                .operatorId(session.getOperatorId())
                .roles(access.access().roles())
                .permissions(access.access().permissions())
                .secondFactorMissing(access.secondFactorMissing())
                .withTwoFactors(session.getAuthentication().isMultiFactor())
                .loggedInAt(session.getAuthentication().at())
                .expiresAt(expiresAt)
                .build();
    }

    /**
     * An operator who loses the permission stops at once, and not when the session is over.
     */
    private boolean isStillAllowed(SessionEntity session) {
        return session.getOperatorId() == null
                || resolveUserAccess.execute(session.getOperatorId()).permissions().contains(IMPERSONATE);
    }
}
