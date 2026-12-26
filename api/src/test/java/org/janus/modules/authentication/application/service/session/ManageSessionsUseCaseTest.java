package org.janus.modules.authentication.application.service.session;

import jakarta.enterprise.event.Event;
import org.janus.modules.authentication.domain.entity.SessionEntity;
import org.janus.modules.authentication.domain.event.SessionEnded;
import org.janus.modules.authentication.port.out.LoginChallengeRepository;
import org.janus.modules.authentication.port.out.SessionRepository;
import org.janus.shared.domain.event.DomainEvent;
import org.janus.shared.domain.result.Result;
import org.janus.shared.infrastructure.properties.SessionProperties;
import org.janus.support.ConfigMappings;
import org.janus.support.TestClock;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("ManageSessionsUseCase")
class ManageSessionsUseCaseTest {

    private static final UUID USER = UUID.randomUUID();
    private static final UUID SESSION = UUID.randomUUID();

    @Mock
    SessionRepository repository;

    @Spy
    SessionProperties properties = ConfigMappings.of(SessionProperties.class, Map.of());

    @Spy
    Clock clock = new TestClock();

    @Mock
    LoginChallengeRepository logins;

    @Mock
    Event<DomainEvent> events;

    @InjectMocks
    ManageSessionsUseCase useCase;

    @Captor
    ArgumentCaptor<DomainEvent> event;

    @Test
    @DisplayName("lists the sessions that did not expire and were used within a week")
    void lists() {
        OffsetDateTime now = OffsetDateTime.now(clock);
        List<SessionEntity> active = List.of(SessionEntity.builder().id(SESSION).build());
        when(repository.findActiveByUserId(USER, now, now.minusDays(7))).thenReturn(active);

        assertThat(useCase.findActive(USER)).isSameAs(active);
    }

    @Test
    @DisplayName("ends a session of the user and tells the others")
    void ends() {
        when(repository.revoke(SESSION, USER)).thenReturn(List.of(SESSION));

        assertThat(useCase.end(USER, SESSION).isSuccess()).isTrue();

        InOrder order = inOrder(repository, events);
        order.verify(repository).revoke(SESSION, USER);
        order.verify(events).fire(new SessionEnded(USER, SESSION));
    }

    @Test
    @DisplayName("does not find a session that is over or of somebody else")
    void unknownSession() {
        when(repository.revoke(SESSION, USER)).thenReturn(List.of());

        assertThat(useCase.end(USER, SESSION))
                .returns(404, Result::getStatus)
                .returns("Session not found", Result::getError);
        verifyNoInteractions(events);
    }

    @Test
    @DisplayName("ends all the sessions, or all but one, and tells the others which ones")
    void endsMany() {
        List<UUID> ended = Stream.generate(UUID::randomUUID).limit(5).toList();
        when(repository.revokeOthers(USER, SESSION)).thenReturn(ended.subList(0, 2));
        when(repository.revokeAllByUserId(USER)).thenReturn(ended.subList(2, 5));

        assertThat(useCase.endOthers(USER, SESSION)).isEqualTo(2);
        assertThat(useCase.endAll(USER)).isEqualTo(3);

        verify(logins).deleteByUserId(USER);
        verify(events, times(5)).fire(event.capture());
        assertThat(event.getAllValues())
                .containsExactlyElementsOf(ended.stream().map(session -> new SessionEnded(USER, session)).toList());
    }

    @Test
    @DisplayName("ends the sessions of one device, and tells the others")
    void endsOnDevice() {
        UUID device = UUID.randomUUID();
        when(repository.revokeAllByDeviceId(device)).thenReturn(List.of(SESSION));

        useCase.endOnDevice(USER, device);

        verify(events).fire(new SessionEnded(USER, SESSION));
        verifyNoMoreInteractions(repository, events);
        verifyNoInteractions(logins);
    }

    @Test
    @DisplayName("ends the sessions in which the user acts as somebody else too, without counting them")
    void endsWhatTheOperatorOpened() {
        UUID ana = UUID.randomUUID();
        when(repository.revokeAllByUserId(USER)).thenReturn(List.of(SESSION));
        SessionEntity asAna = SessionEntity.builder().id(UUID.randomUUID()).userId(ana).build();
        when(repository.revokeAllByOperatorId(USER)).thenReturn(List.of(asAna));

        assertThat(useCase.endAll(USER)).isEqualTo(1);

        verify(events, times(2)).fire(event.capture());
        assertThat(event.getAllValues()).containsExactlyInAnyOrder(
                new SessionEnded(ana, asAna.getId()), new SessionEnded(USER, SESSION));
    }
}
