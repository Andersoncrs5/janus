package org.janus.modules.authentication.application.service.auth;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.authentication.application.dto.auth.TokenResponse;
import org.janus.modules.authentication.application.dto.refreshtoken.CreateRefreshTokenDTO;
import org.janus.modules.authentication.application.dto.session.CreateSessionDTO;
import org.janus.modules.authentication.domain.entity.RefreshTokenEntity;
import org.janus.modules.authentication.domain.entity.SessionEntity;
import org.janus.modules.authentication.port.in.auth.IRegisterUseCase;
import org.janus.modules.authentication.port.in.refreshtoken.ICreateRefreshTokenUseCase;
import org.janus.modules.authentication.port.in.session.ICreateSessionUseCase;
import org.janus.modules.authentication.port.in.token.ITokenService;
import org.janus.modules.authorization.port.in.permission.IFindPermissionSlugsByRoleNameUseCase;
import org.janus.modules.authorization.port.in.userrole.IFindRoleNamesByUserIdUseCase;
import org.janus.modules.identity.application.dto.credential.CreateUserCredentialsDTO;
import org.janus.modules.identity.application.dto.user.CreateUserDTO;
import org.janus.modules.identity.application.mapper.UserMapper;
import org.janus.modules.identity.domain.entity.UserCredentialsEntity;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.modules.identity.port.in.credential.ICreateUserCredentialsUseCase;
import org.janus.modules.identity.port.in.user.ICreateUserUseCase;
import org.janus.shared.domain.exception.InternalServerErrorException;
import org.janus.shared.domain.result.Result;
import org.janus.shared.infrastructure.persistence.tx.ResultTransaction;
import org.janus.shared.infrastructure.properties.JwtProperties;

import java.time.OffsetDateTime;
import java.util.List;

@ApplicationScoped
@RequiredArgsConstructor
public class RegisterUseCase implements IRegisterUseCase {

    private final ICreateUserUseCase createUser;
    private final ICreateSessionUseCase createSession;
    private final ICreateRefreshTokenUseCase createRefreshToken;
    private final IFindRoleNamesByUserIdUseCase findRolesOnlyNameByUserId;
    private final JwtProperties jwtProperties;
    private final UserMapper userMapper;
    private final ITokenService tokenService;
    private final ICreateUserCredentialsUseCase createUserCredential;
    private final IFindPermissionSlugsByRoleNameUseCase findPermissionSlugsByRoleName;

    @Override
    @ResultTransaction
    public Result<TokenResponse> execute(CreateUserDTO dto, String ipAddress, String userAgent) {
        try {
            Result<UserEntity> userResult = createUser.execute(dto);
            if (userResult.isFailure()) return userResult.asFailure();

            UserEntity user = userResult.getData();

            Result<UserCredentialsEntity> credentialsEntityResult = createUserCredential.execute(
                    CreateUserCredentialsDTO.init(
                            dto.getPassword(),
                            null
                    ),
                    user.getId()
            );
            if (credentialsEntityResult.isFailure())
                return credentialsEntityResult.asFailure();

            Result<List<String>> findRoleNameResult = findRolesOnlyNameByUserId.execute(user.getId());
            if (findRoleNameResult.isFailure())
                return findRoleNameResult.asFailure();
            var rolesName = findRoleNameResult.getData();

            Result<List<String>> listResult = findPermissionSlugsByRoleName.execute(rolesName);
            if (listResult.isFailure())
                return listResult.asFailure();

            Result<String> tokenResult = tokenService.generateToken(user, rolesName, listResult.getData());
            if (tokenResult.isFailure()) return tokenResult.asFailure();

            Result<SessionEntity> sessionResult = createSession.execute(new CreateSessionDTO(
                    user.getId(),
                    ipAddress,
                    userAgent,
                    jwtProperties.exp().session()
            ));
            if (sessionResult.isFailure())
                return sessionResult.asFailure();
            SessionEntity session = sessionResult.getData();

            Result<RefreshTokenEntity> refreshTokenResult = createRefreshToken.execute(new CreateRefreshTokenDTO(
                    session.getId(),
                    user.getId()
            ));
            if (refreshTokenResult.isFailure())
                return refreshTokenResult.asFailure();
            RefreshTokenEntity refreshToken = refreshTokenResult.getData();

            TokenResponse tokens = new TokenResponse(
                    tokenResult.getData(),
                    OffsetDateTime.now().plusDays(jwtProperties.exp().token() * 60),
                    refreshToken.getTokenHash(),
                    refreshToken.getExpiresAt(),
                    userMapper.toDTO(user),
                    rolesName
            );

            return Result.created(tokens);
        } catch (RuntimeException e) {
            throw new InternalServerErrorException("Error executing INSERT for table: users", e);
        }
    }

}
