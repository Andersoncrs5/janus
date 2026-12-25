package org.janus.modules.authentication.application.service.session;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.authentication.application.dto.auth.TokenResponse;
import org.janus.modules.authentication.application.service.token.AccessTokenIssuer;
import org.janus.modules.authentication.domain.entity.RefreshTokenEntity;
import org.janus.modules.authentication.domain.entity.SessionEntity;
import org.janus.modules.authentication.port.in.token.IResolveSessionAccessUseCase;
import org.janus.modules.authentication.port.out.RefreshTokenRepository;
import org.janus.modules.authorization.domain.access.UserAccess;
import org.janus.modules.identity.application.mapper.UserMapper;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.modules.keys.domain.token.SignedToken;
import org.janus.shared.domain.security.SecretTokens;
import org.janus.shared.infrastructure.properties.SessionProperties;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.function.Consumer;

/**
 * Issues the tokens that a client uses during a session.
 */
@ApplicationScoped
@RequiredArgsConstructor
public class SessionTokens {

    private final IResolveSessionAccessUseCase resolveAccess;
    private final AccessTokenIssuer accessTokens;
    private final RefreshTokenRepository refreshTokens;
    private final SessionProperties properties;
    private final UserMapper userMapper;
    private final Clock clock;

    public TokenResponse issue(SessionEntity session, UserEntity user) {
        return issue(session, user, stored -> {
        });
    }

    /**
     * Issues tokens in exchange for a refresh token, which does not work again.
     */
    public TokenResponse renew(RefreshTokenEntity used, SessionEntity session, UserEntity user) {
        return issue(session, user, stored -> {
            used.setUsedAt(OffsetDateTime.now(clock));
            used.setReplacedByTokenId(stored.getId());
            refreshTokens.save(used);
        });
    }

    /**
     * Issues another access token, and leaves the refresh token as it is.
     */
    public SignedToken accessToken(SessionEntity session, UserEntity user) {
        return accessTokens.issue(user, session, accessOf(session, user));
    }

    private UserAccess accessOf(SessionEntity session, UserEntity user) {
        return resolveAccess.execute(user.getId(), session.getAuthentication()).access();
    }

    /**
     * Only the hash of the refresh token is stored: it cannot be read again after this.
     */
    private TokenResponse issue(SessionEntity session, UserEntity user, Consumer<RefreshTokenEntity> onStored) {
        UserAccess access = accessOf(session, user);
        SignedToken accessToken = accessTokens.issue(user, session, access);
        String refreshToken = SecretTokens.generate();
        RefreshTokenEntity stored = refreshTokens.insert(RefreshTokenEntity.builder()
                .sessionId(session.getId())
                .userId(user.getId())
                .tokenHash(SecretTokens.hash(refreshToken))
                .expiresAt(earliest(OffsetDateTime.now(clock).plus(properties.idleTimeout()), session.getExpiresAt()))
                .build());
        onStored.accept(stored);
        return new TokenResponse(
                accessToken.value(),
                accessToken.expiresAt(),
                refreshToken,
                stored.getExpiresAt(),
                userMapper.toDTO(user),
                access.roles().stream().sorted().toList(),
                null);
    }

    private static OffsetDateTime earliest(OffsetDateTime a, OffsetDateTime b) {
        return a.isBefore(b) ? a : b;
    }
}
