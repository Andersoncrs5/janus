package org.janus.modules.authentication.application.service.token;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.authentication.application.dto.session.SessionAccess;
import org.janus.modules.authentication.port.in.token.IAuthenticateAccessTokenUseCase;
import org.janus.modules.authentication.port.in.token.IResolveSessionAccessUseCase;
import org.janus.modules.authentication.port.out.SessionRepository;
import org.janus.modules.keys.domain.token.TokenClaims;
import org.janus.modules.keys.domain.token.TokenType;
import org.janus.modules.keys.port.in.token.ITokenSigner;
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

    private final ITokenSigner tokenSigner;
    private final SessionRepository sessions;
    private final IResolveSessionAccessUseCase resolveAccess;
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
        return sessions.findActive(sessionId, userId, OffsetDateTime.now(clock)).map(session -> {
            SessionAccess access = resolveAccess.execute(userId, session.getAuthentication());
            return Caller.builder()
                    .type(Caller.Type.SESSION)
                    .credentialId(sessionId)
                    .userId(userId)
                    .roles(access.access().roles())
                    .permissions(access.access().permissions())
                    .secondFactorMissing(access.secondFactorMissing())
                    .loggedInAt(session.getAuthentication().at())
                    .expiresAt(TokenClaims.expirationOf(claims))
                    .build();
        });
    }
}
