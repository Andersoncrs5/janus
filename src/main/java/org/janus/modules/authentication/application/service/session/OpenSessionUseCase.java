package org.janus.modules.authentication.application.service.session;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.authentication.application.dto.auth.TokenResponse;
import org.janus.modules.authentication.application.dto.refreshtoken.CreateRefreshTokenDTO;
import org.janus.modules.authentication.application.dto.session.CreateSessionDTO;
import org.janus.modules.authentication.domain.entity.RefreshTokenEntity;
import org.janus.modules.authentication.port.in.refreshtoken.ICreateRefreshTokenUseCase;
import org.janus.modules.authentication.port.in.session.ICreateSessionUseCase;
import org.janus.modules.authentication.port.in.session.IOpenSessionUseCase;
import org.janus.modules.authentication.port.in.session.IRevokeAllUserAccessUseCase;
import org.janus.modules.authentication.port.in.token.ITokenService;
import org.janus.modules.authorization.domain.access.UserAccess;
import org.janus.modules.authorization.port.in.access.IResolveUserAccessUseCase;
import org.janus.modules.identity.application.mapper.UserMapper;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.shared.domain.client.ClientInfo;
import org.janus.shared.domain.result.Result;
import org.janus.shared.infrastructure.persistence.tx.ResultTransaction;
import org.janus.shared.infrastructure.properties.JwtProperties;

import java.time.OffsetDateTime;
import java.util.List;

@ApplicationScoped
@RequiredArgsConstructor
public class OpenSessionUseCase implements IOpenSessionUseCase {

    private final IResolveUserAccessUseCase resolveUserAccess;
    private final IRevokeAllUserAccessUseCase revokeAllUserAccess;
    private final ICreateSessionUseCase createSession;
    private final ICreateRefreshTokenUseCase createRefreshToken;
    private final ITokenService tokenService;
    private final JwtProperties properties;
    private final UserMapper userMapper;

    @Override
    @ResultTransaction
    public Result<TokenResponse> execute(UserEntity user, ClientInfo client) {
        UserAccess access = resolveUserAccess.execute(user.getId());
        List<String> roles = access.roles().stream().sorted().toList();
        return tokenService.generateToken(user, roles, List.copyOf(access.permissions()))
                .flatMap(token -> openSession(user, client).flatMap(refreshToken -> Result.ok(new TokenResponse(
                        token,
                        OffsetDateTime.now().plusDays(properties.exp().token() * 60),
                        refreshToken.getTokenHash(),
                        refreshToken.getExpiresAt(),
                        userMapper.toDTO(user),
                        roles))));
    }

    private Result<RefreshTokenEntity> openSession(UserEntity user, ClientInfo client) {
        return revokeAllUserAccess.execute(user.getId())
                .flatMap(revoked -> createSession.execute(new CreateSessionDTO(
                        user.getId(), client.ipAddress(), client.userAgent(), properties.exp().session())))
                .flatMap(session -> createRefreshToken.execute(
                        new CreateRefreshTokenDTO(session.getId(), user.getId())));
    }
}
