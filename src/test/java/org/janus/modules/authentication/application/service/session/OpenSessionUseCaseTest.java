package org.janus.modules.authentication.application.service.session;

import org.janus.modules.authentication.application.dto.auth.TokenResponse;
import org.janus.modules.authentication.application.dto.refreshtoken.CreateRefreshTokenDTO;
import org.janus.modules.authentication.application.dto.session.CreateSessionDTO;
import org.janus.modules.authentication.domain.entity.RefreshTokenEntity;
import org.janus.modules.authentication.domain.entity.SessionEntity;
import org.janus.modules.authentication.port.in.refreshtoken.ICreateRefreshTokenUseCase;
import org.janus.modules.authentication.port.in.session.ICreateSessionUseCase;
import org.janus.modules.authentication.port.in.session.IRevokeAllUserAccessUseCase;
import org.janus.modules.authentication.port.in.token.ITokenService;
import org.janus.modules.authorization.domain.access.Grant;
import org.janus.modules.authorization.domain.access.UserAccess;
import org.janus.modules.authorization.port.in.access.IResolveUserAccessUseCase;
import org.janus.modules.identity.application.mapper.UserMapper;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.shared.domain.client.ClientInfo;
import org.janus.shared.domain.enums.permission.PermissionEffectEnum;
import org.janus.shared.domain.result.Result;
import org.janus.shared.infrastructure.properties.JwtProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mapstruct.factory.Mappers;
import org.mockito.Answers;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("OpenSessionUseCase")
class OpenSessionUseCaseTest {

    private static final ClientInfo CLIENT = new ClientInfo("10.0.0.7", "JUnit");
    private static final UserEntity USER = UserEntity.builder().id(UUID.randomUUID()).email("user@janus.org").build();
    private static final UserAccess ACCESS = new UserAccess(Set.of("support", "admin"), List.of(
            new Grant("admin", "users:read", PermissionEffectEnum.ALLOW, null),
            new Grant("admin", "roles:read", PermissionEffectEnum.ALLOW, null),
            new Grant("support", "roles:read", PermissionEffectEnum.DENY, null)));

    @Mock
    IResolveUserAccessUseCase resolveUserAccess;

    @Mock
    IRevokeAllUserAccessUseCase revokeAllUserAccess;

    @Mock
    ICreateSessionUseCase createSession;

    @Mock
    ICreateRefreshTokenUseCase createRefreshToken;

    @Mock
    ITokenService tokenService;

    @Mock(answer = Answers.RETURNS_DEEP_STUBS)
    JwtProperties properties;

    @Spy
    UserMapper userMapper = Mappers.getMapper(UserMapper.class);

    @InjectMocks
    OpenSessionUseCase useCase;

    @Captor
    ArgumentCaptor<CreateSessionDTO> session;

    @BeforeEach
    void setUp() {
        when(resolveUserAccess.execute(USER.getId())).thenReturn(ACCESS);
    }

    @Test
    @DisplayName("signs a token with what the user can do and opens the session")
    void opensSession() {
        UUID sessionId = UUID.randomUUID();
        RefreshTokenEntity refreshToken = RefreshTokenEntity.builder()
                .tokenHash("refresh").expiresAt(OffsetDateTime.now().plusDays(7)).build();
        when(tokenService.generateToken(any(), any(), any())).thenReturn(Result.ok("signed"));
        when(revokeAllUserAccess.execute(USER.getId())).thenReturn(Result.ok());
        when(createSession.execute(any()))
                .thenReturn(Result.created(SessionEntity.builder().id(sessionId).build()));
        when(createRefreshToken.execute(any())).thenReturn(Result.created(refreshToken));

        Result<TokenResponse> result = useCase.execute(USER, CLIENT);

        assertThat(result.getStatus()).isEqualTo(200);
        assertThat(result.getData())
                .returns("signed", TokenResponse::token)
                .returns("refresh", TokenResponse::refreshToken)
                .returns(refreshToken.getExpiresAt(), TokenResponse::expRefreshToken)
                .returns(List.of("admin", "support"), TokenResponse::roles);
        assertThat(result.getData().user().getEmail()).isEqualTo("user@janus.org");

        InOrder order = inOrder(tokenService, revokeAllUserAccess, createSession, createRefreshToken);
        order.verify(tokenService).generateToken(USER, List.of("admin", "support"), List.of("users:read"));
        order.verify(revokeAllUserAccess).execute(USER.getId());
        order.verify(createSession).execute(session.capture());
        order.verify(createRefreshToken).execute(new CreateRefreshTokenDTO(sessionId, USER.getId()));
        assertThat(session.getValue())
                .returns(USER.getId(), CreateSessionDTO::userId)
                .returns("10.0.0.7", CreateSessionDTO::ipAddress)
                .returns("JUnit", CreateSessionDTO::userAgent);
    }

    @Test
    @DisplayName("opens nothing when the user may not have a token")
    void withoutToken() {
        when(tokenService.generateToken(any(), any(), any())).thenReturn(Result.forbidden("User is inactive"));

        assertThat(useCase.execute(USER, CLIENT).getStatus()).isEqualTo(403);
        verifyNoInteractions(revokeAllUserAccess, createSession, createRefreshToken);
    }

    @Test
    @DisplayName("creates no refresh token when the session could not be opened")
    void withoutSession() {
        when(tokenService.generateToken(any(), any(), any())).thenReturn(Result.ok("signed"));
        when(revokeAllUserAccess.execute(USER.getId())).thenReturn(Result.ok());
        when(createSession.execute(any())).thenReturn(Result.notFound("User not found"));

        assertThat(useCase.execute(USER, CLIENT).getStatus()).isEqualTo(404);
        verifyNoInteractions(createRefreshToken);
    }
}
