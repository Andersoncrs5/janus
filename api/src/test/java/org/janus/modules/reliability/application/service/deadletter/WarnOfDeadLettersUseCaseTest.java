package org.janus.modules.reliability.application.service.deadletter;

import jakarta.enterprise.event.Event;
import org.janus.modules.reliability.domain.event.DeadLettersFound;
import org.janus.modules.reliability.port.out.DeadLetterRepository;
import org.janus.shared.domain.event.DomainEvent;
import org.janus.shared.infrastructure.persistence.tx.AdvisoryLock;
import org.janus.shared.infrastructure.properties.DeadLetterWarningProperties;
import org.janus.support.ConfigMappings;
import org.janus.support.TestClock;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("WarnOfDeadLettersUseCase")
class WarnOfDeadLettersUseCaseTest {

    private static final String LOCK = "janus.dead-letter-warnings";

    TestClock clock = new TestClock();

    @Mock
    AdvisoryLock lock;
    @Mock
    DeadLetterRepository repository;
    @Mock
    Event<DomainEvent> events;
    @Captor
    ArgumentCaptor<DeadLettersFound> found;

    private WarnOfDeadLettersUseCase useCase(Map<String, String> settings) {
        return new WarnOfDeadLettersUseCase(lock, repository,
                ConfigMappings.of(DeadLetterWarningProperties.class, settings), events, clock);
    }

    @Test
    @DisplayName("tells at once about the first letters, and notes that somebody knows about them now")
    void first() {
        when(lock.tryAcquire(LOCK)).thenReturn(true);
        when(repository.findLastWarning()).thenReturn(Optional.empty());
        when(repository.markWarned(clock.now())).thenReturn(new TreeMap<>(Map.of("events", 3L, "emails", 1L)));

        useCase(Map.of()).execute();

        InOrder order = inOrder(lock, repository, events);
        order.verify(lock).tryAcquire(LOCK);
        order.verify(repository).findLastWarning();
        order.verify(repository).markWarned(clock.now());
        order.verify(events).fire(found.capture());
        assertThat(found.getValue()).isEqualTo(new DeadLettersFound(4, List.of("emails", "events")));
    }

    @ParameterizedTest(name = "{0} after the last warning: {1}")
    @CsvSource({"PT59M59S, false", "PT1H, true", "P1D, true"})
    @DisplayName("waits for an hour before it tells about others, so that many letters are one warning")
    void pause(Duration sinceTheLast, boolean warns) {
        when(lock.tryAcquire(LOCK)).thenReturn(true);
        when(repository.findLastWarning()).thenReturn(Optional.of(clock.now().minus(sinceTheLast)));
        lenient().when(repository.markWarned(clock.now())).thenReturn(Map.of("commands", 1L));

        useCase(Map.of()).execute();

        verify(repository, times(warns ? 1 : 0)).markWarned(any());
        verify(events, times(warns ? 1 : 0)).fire(new DeadLettersFound(1, List.of("commands")));
    }

    @Test
    @DisplayName("waits for as long as the settings say")
    void settings() {
        when(lock.tryAcquire(LOCK)).thenReturn(true);
        when(repository.findLastWarning()).thenReturn(Optional.of(clock.now().minusMinutes(61)));

        useCase(Map.of("janus.dead-letters.warnings.at-most-every", "P1D")).execute();

        verify(repository, never()).markWarned(any());
    }

    @Test
    @DisplayName("says nothing when everybody knows already")
    void nothingNew() {
        when(lock.tryAcquire(LOCK)).thenReturn(true);
        when(repository.markWarned(clock.now())).thenReturn(Map.of());

        useCase(Map.of()).execute();

        verifyNoInteractions(events);
    }

    @Test
    @DisplayName("leaves it to the instance that is already doing it")
    void oneAtATime() {
        when(lock.tryAcquire(LOCK)).thenReturn(false);

        useCase(Map.of()).execute();

        verifyNoInteractions(repository, events);
    }

    @Test
    @DisplayName("does nothing when nobody wants to know")
    void turnedOff() {
        useCase(Map.of("janus.dead-letters.warnings.enabled", "false")).execute();

        verifyNoInteractions(lock, repository, events);
    }
}
