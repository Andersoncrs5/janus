package org.janus.modules.authentication.application.service.session;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.authentication.application.dto.auth.TokenResponse;
import org.janus.modules.authentication.domain.entity.RefreshTokenEntity;
import org.janus.modules.authentication.domain.entity.SessionEntity;
import org.janus.modules.authentication.port.in.token.ITokenService;
import org.janus.modules.authentication.port.out.RefreshTokenRepository;
import org.janus.modules.authorization.domain.access.UserAccess;
import org.janus.modules.authorization.port.in.access.IResolveUserAccessUseCase;
import org.janus.modules.identity.application.mapper.UserMapper;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.shared.domain.result.Result;
import org.janus.shared.domain.security.SecretTokens;
import org.janus.shared.infrastructure.properties.JwtProperties;
import org.janus.shared.infrastructure.properties.SessionProperties;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.List;

/**
 * Issues the tokens that a client uses during a session.
 */
@ApplicationScoped
@RequiredArgsConstructor
public class SessionTokens {

    private final IResolveUserAccessUseCase resolveUserAccess;
    private final ITokenService tokenService;
    private final RefreshTokenRepository refreshTokens;
    private final SessionProperties properties;
    private final JwtProperties jwtProperties;
    private final UserMapper userMapper;
    private final Clock clock;

    /**
     * Only the hash of the refresh token is stored: it cannot be read again after this.
     */
    public Result<TokenResponse> issue(SessionEntity session, UserEntity user) {
        UserAccess access = resolveUserAccess.execute(user.getId());
        List<String> roles = access.roles().stream().sorted().toList();
        return tokenService.generateToken(user, roles, List.copyOf(access.permissions())).flatMap(accessToken -> {
            OffsetDateTime now = OffsetDateTime.now(clock);
            String refreshToken = SecretTokens.generate();
            RefreshTokenEntity stored = refreshTokens.insert(RefreshTokenEntity.builder()
                    .sessionId(session.getId())
                    .userId(user.getId())
                    .tokenHash(SecretTokens.hash(refreshToken))
                    .expiresAt(earliest(now.plus(properties.idleTimeout()), session.getExpiresAt()))
                    .build());
            return Result.ok(new TokenResponse(
                    accessToken,
                    now.plusHours(jwtProperties.exp().token()),
                    refreshToken,
                    stored.getExpiresAt(),
                    userMapper.toDTO(user),
                    roles));
        });
    }

    private static OffsetDateTime earliest(OffsetDateTime a, OffsetDateTime b) {
        return a.isBefore(b) ? a : b;
    }
}
