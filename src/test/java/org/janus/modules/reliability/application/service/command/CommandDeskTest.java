package org.janus.modules.reliability.application.service.command;

import jakarta.enterprise.event.Event;
import org.janus.modules.reliability.domain.command.Command;
import org.janus.modules.reliability.domain.event.CommandCompleted;
import org.janus.modules.reliability.domain.event.CommandRefused;
import org.janus.modules.reliability.domain.inbox.InboxMessage;
import org.janus.modules.reliability.domain.inbox.InboxStatus;
import org.janus.modules.reliability.port.out.InboxRepository;
import org.janus.shared.domain.deadletter.DeadLetter;
import org.janus.shared.domain.deadletter.DeadLetters;
import org.janus.shared.domain.event.DomainEvent;
import org.janus.shared.domain.result.Result;
import org.janus.shared.domain.security.Caller;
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

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.janus.modules.reliability.CommandSamples.command;
import static org.janus.modules.reliability.DeadLetterSamples.letter;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("CommandDesk")
class CommandDeskTest {

    private static final Caller SHOP =
            Caller.builder().type(Caller.Type.APPLICATION).applicationId(UUID.randomUUID()).build();
    private static final Command COMMAND = command("door.open", "{}");
    private static final UUID DOOR = UUID.randomUUID();

    @Mock
    InboxRepository inbox;

    @Mock
    CommandRunner runner;

    @Mock
    CommandLetters letters;

    @Mock
    DeadLetters deadLetters;

    @Mock
    Event<DomainEvent> events;

    @Spy
    TestClock clock = new TestClock();

    @InjectMocks
    CommandDesk desk;

    @Captor
    ArgumentCaptor<InboxMessage> stored;

    @Test
    @DisplayName("remembers a command, does it, and tells how it went")
    void accepts() {
        when(inbox.insert(any())).thenReturn(true);
        when(runner.run(COMMAND, SHOP)).thenReturn(Result.created(DOOR));

        assertThat(desk.accept(COMMAND, SHOP).isSuccess()).isTrue();

        InOrder order = inOrder(inbox, runner, events);
        order.verify(inbox).insert(stored.capture());
        order.verify(runner).run(COMMAND, SHOP);
        order.verify(inbox).complete(stored.getValue().id(), DOOR);
        order.verify(events).fire(new CommandCompleted("order-1", COMMAND.source(), "door.open", DOOR));
        assertThat(stored.getValue())
                .returns(SHOP.applicationId(), InboxMessage::senderId)
                .returns("order-1", InboxMessage::messageId)
                .returns("door.open", InboxMessage::type)
                .returns(InboxStatus.COMPLETED, InboxMessage::status)
                .returns(clock.now(), InboxMessage::receivedAt);
    }

    @Test
    @DisplayName("does nothing with a command that came before")
    void duplicate() {
        when(inbox.insert(any())).thenReturn(false);

        assertThat(desk.accept(COMMAND, SHOP)).returns(CommandDesk.DUPLICATE, Result::getCode);

        verifyNoInteractions(runner, events, deadLetters);
    }

    @Test
    @DisplayName("says nothing about a command that could not be done, because its transaction is undone")
    void undone() {
        when(inbox.insert(any())).thenReturn(true);
        when(runner.run(COMMAND, SHOP)).thenReturn(Result.conflict("It is open"));

        assertThat(desk.accept(COMMAND, SHOP).getError()).isEqualTo("It is open");

        verify(inbox, never()).complete(any(), any());
        verifyNoInteractions(events, deadLetters);
    }

    @Test
    @DisplayName("remembers a refused command, tells the application why, and leaves it to an operator")
    void refuses() {
        DeadLetter letter = letter("commands");
        when(inbox.insert(any())).thenReturn(true);
        when(letters.of(any(), eq("{message}"))).thenReturn(letter);

        desk.refuse(COMMAND, "{message}", SHOP, Result.conflict("It is open"));

        InOrder order = inOrder(inbox, deadLetters, events);
        order.verify(inbox).insert(stored.capture());
        order.verify(deadLetters).keep(letter);
        order.verify(events).fire(
                new CommandRefused("order-1", COMMAND.source(), "door.open", "conflict", "It is open"));
        assertThat(stored.getValue())
                .returns(SHOP.applicationId(), InboxMessage::senderId)
                .returns(InboxStatus.REFUSED, InboxMessage::status)
                .returns("conflict", InboxMessage::code)
                .returns("It is open", InboxMessage::reason);
        verify(letters).of(stored.getValue(), "{message}");
    }

    @Test
    @DisplayName("refuses a command only once")
    void refusesOnce() {
        when(inbox.insert(any())).thenReturn(false);

        desk.refuse(COMMAND, "{message}", null, Result.unauthorized("Who are you?"));

        verifyNoInteractions(events, deadLetters);
    }
}
