package org.janus.modules.reliability.application.service.deadletter;

import jakarta.enterprise.event.Event;
import org.janus.modules.reliability.domain.event.DeadLetterDiscarded;
import org.janus.modules.reliability.domain.event.DeadLetterResent;
import org.janus.modules.reliability.port.out.DeadLetterRepository;
import org.janus.shared.domain.deadletter.DeadLetter;
import org.janus.shared.domain.deadletter.DeadLetterQueue;
import org.janus.shared.domain.event.DomainEvent;
import org.janus.shared.domain.result.Result;
import org.janus.shared.domain.security.Caller;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.janus.modules.reliability.DeadLetterSamples.letter;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("ManageDeadLettersUseCase")
class ManageDeadLettersUseCaseTest {

    private static final DeadLetter LETTER = letter("doors");
    private static final Caller OPERATOR = Caller.builder().userId(UUID.randomUUID()).build();

    @Mock
    DeadLetterRepository repository;
    @Mock
    DeadLetterQueue doors;
    @Mock
    DeadLetterQueue roofs;
    @Mock
    Event<DomainEvent> events;

    private ManageDeadLettersUseCase useCase;

    @BeforeEach
    void setUp() {
        when(doors.name()).thenReturn("doors");
        when(roofs.name()).thenReturn("roofs");
        useCase = new ManageDeadLettersUseCase(repository, List.of(doors, roofs), events);
    }

    @Test
    @DisplayName("gives a letter back to its queue, and says who did it after it worked")
    void resends() {
        when(repository.findForUpdate(LETTER.id())).thenReturn(Optional.of(LETTER));
        when(doors.resend(LETTER, OPERATOR)).thenReturn(Result.ok());

        assertThat(useCase.resend(LETTER.id(), OPERATOR).isSuccess()).isTrue();

        InOrder order = inOrder(repository, doors, events);
        order.verify(repository).findForUpdate(LETTER.id());
        order.verify(doors).resend(LETTER, OPERATOR);
        order.verify(events).fire(new DeadLetterResent(LETTER.id(), "doors", "door.opened"));
        verify(roofs, never()).resend(any(), any());
    }

    @Test
    @DisplayName("says why a letter cannot go again")
    void refused() {
        when(repository.findForUpdate(LETTER.id())).thenReturn(Optional.of(LETTER));
        when(doors.resend(LETTER, OPERATOR)).thenReturn(Result.conflict("Nobody listens"));

        assertThat(useCase.resend(LETTER.id(), OPERATOR))
                .returns(409, Result::getStatus)
                .returns("Nobody listens", Result::getError);
        verifyNoInteractions(events);
    }

    @Test
    @DisplayName("cannot give back a letter of a queue that is no more")
    void unknownQueue() {
        DeadLetter old = letter("chimneys");
        when(repository.findForUpdate(old.id())).thenReturn(Optional.of(old));

        assertThat(useCase.resend(old.id(), OPERATOR).getStatus()).isEqualTo(409);
        verifyNoInteractions(events);
    }

    @Test
    @DisplayName("throws a letter away for good, and says who did it")
    void discards() {
        when(repository.findForUpdate(LETTER.id())).thenReturn(Optional.of(LETTER));

        assertThat(useCase.discard(LETTER.id()).isSuccess()).isTrue();

        verify(events).fire(new DeadLetterDiscarded(LETTER.id(), "doors", "door.opened"));
        verify(doors, never()).resend(any(), any());
    }

    @Test
    @DisplayName("does nothing with a letter that somebody took before")
    void gone() {
        when(repository.findForUpdate(LETTER.id())).thenReturn(Optional.empty());

        assertThat(useCase.resend(LETTER.id(), OPERATOR).getStatus()).isEqualTo(404);
        assertThat(useCase.discard(LETTER.id()).getStatus()).isEqualTo(404);
        verifyNoInteractions(events);
    }

    @Test
    @DisplayName("shows what is in a letter, but not when the queue has secrets in them")
    void shows() {
        DeadLetter secret = letter("roofs");
        DeadLetter old = letter("chimneys");
        when(roofs.hasSecrets()).thenReturn(true);
        when(repository.findById(LETTER.id())).thenReturn(Optional.of(LETTER));
        when(repository.findById(secret.id())).thenReturn(Optional.of(secret));
        when(repository.findById(old.id())).thenReturn(Optional.of(old));

        assertThat(useCase.findById(LETTER.id()).getData().payload()).isEqualTo(LETTER.payload());
        assertThat(useCase.findById(secret.id()).getData().payload()).isNull();
        assertThat(useCase.findById(old.id()).getData().payload()).as("nobody knows").isNull();
    }
}
