package org.janus.modules.authentication.application.service.session;

import org.janus.modules.authentication.application.dto.auth.TokenResponse;
import org.janus.modules.authentication.domain.entity.RefreshTokenEntity;
import org.janus.modules.authentication.domain.entity.SessionEntity;
import org.janus.modules.authentication.port.in.token.ITokenService;
import org.janus.modules.authentication.port.out.RefreshTokenRepository;
import org.janus.modules.authorization.domain.access.Grant;
import org.janus.modules.authorization.domain.access.UserAccess;
import org.janus.modules.authorization.port.in.access.IResolveUserAccessUseCase;
import org.janus.modules.identity.application.mapper.UserMapper;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.shared.domain.enums.permission.PermissionEffectEnum;
import org.janus.shared.domain.result.Result;
import org.janus.shared.domain.security.SecretTokens;
import org.janus.shared.infrastructure.properties.JwtProperties;
import org.janus.shared.infrastructure.properties.SessionProperties;
import org.janus.support.ConfigMappings;
import org.janus.support.TestClock;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mapstruct.factory.Mappers;
import org.mockito.Answers;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.AdditionalAnswers.returnsFirstArg;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("SessionTokens")
class SessionTokensTest {

    private static final OffsetDateTime NOW = OffsetDateTime.ofInstant(TestClock.START, ZoneOffset.UTC);
    private static final UserEntity USER = UserEntity.builder().id(UUID.randomUUID()).email("user@janus.org").build();
    private static final UserAccess ACCESS = new UserAccess(Set.of("support", "admin"), List.of(
            new Grant("admin", "users:read", PermissionEffectEnum.ALLOW, null),
            new Grant("admin", "roles:read", PermissionEffectEnum.ALLOW, null),
            new Grant("support", "roles:read", PermissionEffectEnum.DENY, null)));

    @Mock
    IResolveUserAccessUseCase resolveUserAccess;

    @Mock
    ITokenService tokenService;

    @Mock
    RefreshTokenRepository refreshTokens;

    @Spy
    SessionProperties properties = ConfigMappings.of(SessionProperties.class, Map.of());

    @Mock(answer = Answers.RETURNS_DEEP_STUBS)
    JwtProperties jwtProperties;

    @Spy
    UserMapper userMapper = Mappers.getMapper(UserMapper.class);

    @Spy
    Clock clock = new TestClock();

    @InjectMocks
    SessionTokens tokens;

    @Captor
    ArgumentCaptor<RefreshTokenEntity> stored;

    private SessionEntity session(Duration lifetime) {
        return SessionEntity.builder().id(UUID.randomUUID()).expiresAt(NOW.plus(lifetime)).build();
    }

    @BeforeEach
    void setUp() {
        when(resolveUserAccess.execute(USER.getId())).thenReturn(ACCESS);
    }

    @Test
    @DisplayName("gives an access token with what the user can do and a refresh token")
    void issuesTokens() {
        SessionEntity session = session(Duration.ofDays(30));
        when(tokenService.generateToken(USER, List.of("admin", "support"), List.of("users:read")))
                .thenReturn(Result.ok("signed"));
        when(refreshTokens.insert(any())).then(returnsFirstArg());

        TokenResponse response = tokens.issue(session, USER).getData();

        verify(refreshTokens).insert(stored.capture());
        assertThat(stored.getValue())
                .returns(session.getId(), RefreshTokenEntity::getSessionId)
                .returns(USER.getId(), RefreshTokenEntity::getUserId)
                .returns(SecretTokens.hash(response.refreshToken()), RefreshTokenEntity::getTokenHash);
        assertThat(response)
                .returns("signed", TokenResponse::token)
                .returns(NOW.plusDays(7), TokenResponse::expRefreshToken)
                .returns(List.of("admin", "support"), TokenResponse::roles);
        assertThat(response.user().getEmail()).isEqualTo("user@janus.org");
    }

    @Test
    @DisplayName("gives no refresh token that outlives its session")
    void sessionEnds() {
        when(tokenService.generateToken(any(), any(), any())).thenReturn(Result.ok("signed"));
        when(refreshTokens.insert(any())).then(returnsFirstArg());

        assertThat(tokens.issue(session(Duration.ofDays(2)), USER).getData().expRefreshToken())
                .isEqualTo(NOW.plusDays(2));
    }

    @Test
    @DisplayName("stores nothing when the user may not have a token")
    void withoutAccessToken() {
        when(tokenService.generateToken(any(), any(), any())).thenReturn(Result.forbidden("User is inactive"));

        assertThat(tokens.issue(session(Duration.ofDays(30)), USER).getStatus()).isEqualTo(403);
        verifyNoInteractions(refreshTokens);
    }
}
