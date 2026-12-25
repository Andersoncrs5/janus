package org.janus.modules.authentication.application.service.session;

import jakarta.enterprise.event.Event;
import org.janus.modules.authentication.domain.entity.RefreshTokenEntity;
import org.janus.modules.authentication.domain.entity.SessionEntity;
import org.janus.modules.authentication.domain.event.RefreshTokenReused;
import org.janus.modules.authentication.port.in.session.IManageSessionsUseCase;
import org.janus.modules.authentication.port.out.RefreshTokenRepository;
import org.janus.modules.authentication.port.out.SessionRepository;
import org.janus.modules.device.domain.recognition.DeviceSuspicion;
import org.janus.modules.device.port.in.IRecognizeDeviceUseCase;
import org.janus.shared.domain.event.DomainEvent;
import org.janus.shared.domain.result.Result;
import org.janus.shared.domain.security.SecretTokens;
import org.janus.shared.infrastructure.properties.SessionProperties;
import org.janus.support.ConfigMappings;
import org.janus.support.TestClock;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.OffsetDateTime;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("ReusedRefreshTokens")
class ReusedRefreshTokensTest {

    private static final String HASH = SecretTokens.hash("token");
    private static final UUID USER = UUID.randomUUID();
    private static final UUID SESSION = UUID.randomUUID();

    @Mock
    RefreshTokenRepository refreshTokens;

    @Mock
    IManageSessionsUseCase sessions;

    @Mock
    SessionRepository repository;

    @Mock
    IRecognizeDeviceUseCase devices;

    @Spy
    SessionProperties properties = ConfigMappings.of(SessionProperties.class, Map.of());

    @Mock
    Event<DomainEvent> events;

    @Spy
    TestClock clock = new TestClock();

    @InjectMocks
    ReusedRefreshTokens reused;

    private void givenTokenUsedAt(OffsetDateTime usedAt) {
        when(refreshTokens.findByTokenHash(HASH)).thenReturn(Optional.of(
                RefreshTokenEntity.builder().userId(USER).sessionId(SESSION).usedAt(usedAt).build()));
    }

    @Test
    @DisplayName("ends the session of a token that comes back after it was exchanged, suspects its device, and tells the others")
    void reused() {
        givenTokenUsedAt(clock.now().minusSeconds(11));
        UUID device = UUID.randomUUID();
        when(sessions.end(USER, SESSION)).thenReturn(Result.ok());
        when(repository.findById(SESSION))
                .thenReturn(Optional.of(SessionEntity.builder().id(SESSION).deviceId(device).build()));

        reused.check(HASH);

        InOrder order = inOrder(sessions, devices, events);
        order.verify(sessions).end(USER, SESSION);
        order.verify(devices).suspect(device, DeviceSuspicion.COPIED_SESSION);
        order.verify(events).fire(new RefreshTokenReused(USER, SESSION));
    }

    @Test
    @DisplayName("has nothing to tell when the session is over already")
    void ended() {
        givenTokenUsedAt(clock.now().minusSeconds(11));
        when(sessions.end(USER, SESSION)).thenReturn(Result.notFound("Session not found"));

        reused.check(HASH);

        verifyNoInteractions(devices, events);
    }

    @Test
    @DisplayName("takes a token that comes back at once for an accident of the client")
    void accident() {
        givenTokenUsedAt(clock.now().minusSeconds(10));

        reused.check(HASH);

        verifyNoInteractions(sessions, devices, events);
    }

    @Test
    @DisplayName("has nothing against a token that only expired")
    void expired() {
        givenTokenUsedAt(null);

        reused.check(HASH);

        verifyNoInteractions(sessions, devices, events);
    }

    @Test
    @DisplayName("ignores a token that does not exist")
    void unknown() {
        when(refreshTokens.findByTokenHash(HASH)).thenReturn(Optional.empty());

        reused.check(HASH);

        verifyNoInteractions(sessions, devices, events);
    }
}
