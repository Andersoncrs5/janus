package org.janus.modules.authentication.application.service.session;

import org.janus.modules.authentication.application.dto.auth.TokenResponse;
import org.janus.modules.authentication.application.dto.session.SessionAccess;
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
import org.janus.support.ConfigMappings;
import org.janus.support.TestClock;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mapstruct.factory.Mappers;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InOrder;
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
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("SessionTokens")
class SessionTokensTest {

    private static final OffsetDateTime NOW = OffsetDateTime.ofInstant(TestClock.START, ZoneOffset.UTC);
    private static final UserEntity USER = UserEntity.builder().id(UUID.randomUUID()).email("user@janus.org").build();
    private static final UserAccess ACCESS = new UserAccess(Set.of("support", "admin"), List.of());

    @Mock
    IResolveSessionAccessUseCase resolveAccess;

    @Mock
    AccessTokenIssuer accessTokens;

    @Mock
    RefreshTokenRepository refreshTokens;

    @Spy
    SessionProperties properties = ConfigMappings.of(SessionProperties.class, Map.of());

    @Spy
    UserMapper userMapper = Mappers.getMapper(UserMapper.class);

    @Spy
    Clock clock = new TestClock();

    @InjectMocks
    SessionTokens tokens;

    @Captor
    ArgumentCaptor<RefreshTokenEntity> stored;

    @BeforeEach
    void setUp() {
        when(resolveAccess.execute(eq(USER.getId()), any())).thenReturn(new SessionAccess(ACCESS, false));
        when(accessTokens.issue(eq(USER), any(), eq(ACCESS)))
                .thenReturn(new SignedToken("signed", "id", NOW.plusMinutes(15)));
        lenient().when(refreshTokens.insert(any())).then(returnsFirstArg());
    }

    private static SessionEntity session(Duration lifetime) {
        return SessionEntity.builder().id(UUID.randomUUID()).expiresAt(NOW.plus(lifetime)).build();
    }

    @Test
    @DisplayName("gives an access token and a refresh token, of which it only keeps the hash")
    void issuesTokens() {
        SessionEntity session = session(Duration.ofDays(30));

        TokenResponse response = tokens.issue(session, USER);

        verify(accessTokens).issue(USER, session, ACCESS);
        verify(refreshTokens).insert(stored.capture());
        assertThat(stored.getValue())
                .returns(session.getId(), RefreshTokenEntity::getSessionId)
                .returns(USER.getId(), RefreshTokenEntity::getUserId)
                .returns(SecretTokens.hash(response.refreshToken()), RefreshTokenEntity::getTokenHash);
        assertThat(response)
                .returns("signed", TokenResponse::token)
                .returns(NOW.plusMinutes(15), TokenResponse::expToken)
                .returns(NOW.plusDays(7), TokenResponse::expRefreshToken)
                .returns(List.of("admin", "support"), TokenResponse::roles);
        assertThat(response.user().getEmail()).isEqualTo("user@janus.org");
    }

    @Test
    @DisplayName("marks the exchanged refresh token as used, and which one took its place")
    void renewsTokens() {
        RefreshTokenEntity used = RefreshTokenEntity.builder().id(UUID.randomUUID()).build();
        when(refreshTokens.insert(any())).then(call -> {
            RefreshTokenEntity token = call.getArgument(0);
            token.setId(UUID.randomUUID());
            return token;
        });

        TokenResponse response = tokens.renew(used, session(Duration.ofDays(30)), USER);

        InOrder order = inOrder(refreshTokens);
        order.verify(refreshTokens).insert(stored.capture());
        order.verify(refreshTokens).save(used);
        assertThat(used)
                .returns(NOW, RefreshTokenEntity::getUsedAt)
                .returns(stored.getValue().getId(), RefreshTokenEntity::getReplacedByTokenId);
        assertThat(stored.getValue().getTokenHash()).isEqualTo(SecretTokens.hash(response.refreshToken()));
    }

    @Test
    @DisplayName("gives no refresh token that outlives its session")
    void sessionEnds() {
        assertThat(tokens.issue(session(Duration.ofDays(2)), USER).expRefreshToken()).isEqualTo(NOW.plusDays(2));
    }

    @Test
    @DisplayName("gives an access token alone, without touching the refresh token")
    void accessToken() {
        SessionEntity session = session(Duration.ofDays(30));

        assertThat(tokens.accessToken(session, USER).value()).isEqualTo("signed");

        verifyNoInteractions(refreshTokens);
    }
}
