package org.janus.modules.authentication.application.service.session;

import org.janus.modules.authentication.application.dto.auth.TokenResponse;
import org.janus.modules.authentication.domain.entity.RefreshTokenEntity;
import org.janus.modules.authentication.domain.entity.SessionEntity;
import org.janus.modules.authentication.port.out.RefreshTokenRepository;
import org.janus.modules.authentication.port.out.SessionRepository;
import org.janus.modules.device.port.in.IRecognizeDeviceUseCase;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.modules.identity.port.in.user.IFindUserByIdUseCase;
import org.janus.shared.domain.client.ClientInfo;
import org.janus.shared.domain.result.Result;
import org.janus.shared.infrastructure.properties.SessionProperties;
import org.janus.support.ConfigMappings;
import org.janus.support.TestClock;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("RefreshTokenRotation")
class RefreshTokenRotationTest {

    private static final ClientInfo CLIENT = new ClientInfo("10.0.0.7", "JUnit");
    private static final OffsetDateTime NOW = OffsetDateTime.ofInstant(TestClock.START, ZoneOffset.UTC);
    private static final SessionEntity SESSION = SessionEntity.builder()
            .id(UUID.randomUUID()).deviceId(UUID.randomUUID()).build();
    private static final UserEntity USER = UserEntity.builder().id(UUID.randomUUID()).build();
    private static final RefreshTokenEntity TOKEN = RefreshTokenEntity.builder()
            .sessionId(SESSION.getId()).userId(USER.getId()).build();

    @Mock
    RefreshTokenRepository refreshTokens;

    @Mock
    SessionRepository sessions;

    @Mock
    IRecognizeDeviceUseCase devices;

    @Mock
    IFindUserByIdUseCase findUser;

    @Mock
    SessionTokens tokens;

    @Spy
    SessionProperties properties = ConfigMappings.of(SessionProperties.class, Map.of());
    @Spy
    Clock clock = new TestClock();

    @InjectMocks
    RefreshTokenRotation rotation;

    private void assertRefused() {
        assertThat(rotation.rotate("hash", CLIENT))
                .returns(401, Result::getStatus)
                .returns("The refresh token is invalid or has expired", Result::getError);
        verifyNoInteractions(devices, tokens);
    }

    @Test
    @DisplayName("renews the session and exchanges the token, which it locks first")
    void rotates() {
        TokenResponse response = new TokenResponse("access", null, "refresh", null, null, List.of(), null);
        when(refreshTokens.findUsableForUpdate("hash", NOW)).thenReturn(Optional.of(TOKEN));
        when(sessions.renew(SESSION.getId(), CLIENT, NOW, NOW.minusDays(7))).thenReturn(Optional.of(SESSION));
        when(findUser.execute(USER.getId())).thenReturn(Result.ok(USER));
        when(tokens.renew(TOKEN, SESSION, USER)).thenReturn(response);

        assertThat(rotation.rotate("hash", CLIENT).getData()).isSameAs(response);

        InOrder order = inOrder(refreshTokens, sessions, devices, tokens);
        order.verify(refreshTokens).findUsableForUpdate("hash", NOW);
        order.verify(sessions).renew(SESSION.getId(), CLIENT, NOW, NOW.minusDays(7));
        order.verify(devices).see(SESSION.getDeviceId(), CLIENT);
        order.verify(tokens).renew(TOKEN, SESSION, USER);
    }

    @Test
    @DisplayName("refuses a token that is unknown, expired or used")
    void unusableToken() {
        when(refreshTokens.findUsableForUpdate("hash", NOW)).thenReturn(Optional.empty());

        assertRefused();
        verifyNoInteractions(sessions, findUser);
    }

    @Test
    @DisplayName("refuses the token of a session that ended")
    void endedSession() {
        when(refreshTokens.findUsableForUpdate("hash", NOW)).thenReturn(Optional.of(TOKEN));
        when(sessions.renew(SESSION.getId(), CLIENT, NOW, NOW.minusDays(7))).thenReturn(Optional.empty());

        assertRefused();
    }

    static Stream<Result<UserEntity>> nobody() {
        return Stream.of(
                Result.notFound("User not found"),
                Result.ok(UserEntity.builder().id(USER.getId()).isActive(false).build()));
    }

    @ParameterizedTest
    @MethodSource("nobody")
    @DisplayName("refuses the token of a user that was deleted or deactivated")
    void endedUser(Result<UserEntity> user) {
        when(refreshTokens.findUsableForUpdate("hash", NOW)).thenReturn(Optional.of(TOKEN));
        when(sessions.renew(SESSION.getId(), CLIENT, NOW, NOW.minusDays(7))).thenReturn(Optional.of(SESSION));
        when(findUser.execute(USER.getId())).thenReturn(user);

        assertRefused();
    }
}
