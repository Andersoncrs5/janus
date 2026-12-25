package org.janus.modules.reliability.application.service.command;

import jakarta.enterprise.event.Event;
import org.janus.modules.reliability.domain.command.Command;
import org.janus.modules.reliability.domain.command.CommandMessage;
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
import org.janus.shared.domain.security.Hashes;
import org.janus.support.TestClock;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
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

import java.time.Duration;
import java.util.HexFormat;
import java.util.Optional;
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
    private static final CommandMessage MESSAGE = new CommandMessage("ana", "{message}", 0);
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

    private InboxMessage waiting() {
        return InboxMessage.builder().id(UUID.randomUUID()).senderId(SHOP.id()).messageId("order-1")
                .source(COMMAND.source()).type("door.open").status(InboxStatus.WAITING)
                .receivedAt(clock.now().minusMinutes(1)).waits(1).nextAttemptAt(clock.now())
                .keyHash(hash("ana")).contentHash(hash("{message}"))
                .build();
    }

    private static String hash(String text) {
        return HexFormat.of().formatHex(Hashes.sha256(text));
    }

    @Nested
    @DisplayName("does a command")
    class Accepts {

        @Test
        @DisplayName("that it remembers, and tells how it went")
        void accepts() {
            when(inbox.insert(any())).thenReturn(true);
            when(runner.run(COMMAND, SHOP)).thenReturn(Result.created(DOOR));

            assertThat(desk.accept(COMMAND, SHOP).isSuccess()).isTrue();

            InOrder order = inOrder(inbox, runner, events);
            order.verify(inbox).findWaitingForUpdate(SHOP.id(), "order-1");
            order.verify(inbox).insert(stored.capture());
            order.verify(runner).run(COMMAND, SHOP);
            order.verify(inbox).update(stored.getValue().toBuilder().resultId(DOOR).build());
            order.verify(events).fire(new CommandCompleted("order-1", COMMAND.source(), "door.open", DOOR));
            assertThat(stored.getValue())
                    .returns(SHOP.applicationId(), InboxMessage::senderId)
                    .returns("order-1", InboxMessage::messageId)
                    .returns("door.open", InboxMessage::type)
                    .returns(InboxStatus.COMPLETED, InboxMessage::status)
                    .returns(0, InboxMessage::waits)
                    .returns(clock.now(), InboxMessage::receivedAt);
        }

        @Test
        @DisplayName("that waited, and forgets what it only needed for that")
        void acceptsWaiting() {
            InboxMessage waiting = waiting();
            when(inbox.findWaitingForUpdate(SHOP.id(), "order-1")).thenReturn(Optional.of(waiting));
            when(runner.run(COMMAND, SHOP)).thenReturn(Result.created(DOOR));

            assertThat(desk.accept(COMMAND, SHOP).isSuccess()).isTrue();

            verify(inbox, never()).insert(any());
            verify(inbox).update(stored.capture());
            assertThat(stored.getValue()).isEqualTo(waiting.toBuilder().status(InboxStatus.COMPLETED).resultId(DOOR)
                    .nextAttemptAt(null).keyHash(null).contentHash(null).build());
            assertThat(stored.getValue().waits()).as("how often it waited stays").isEqualTo(1);
        }

        @Test
        @DisplayName("not again when it came before")
        void duplicate() {
            when(inbox.insert(any())).thenReturn(false);

            assertThat(desk.accept(COMMAND, SHOP)).returns(CommandDesk.DUPLICATE, Result::getCode);

            verifyNoInteractions(runner, events, deadLetters);
        }

        @Test
        @DisplayName("and says nothing when it could not be done, because its transaction is undone")
        void undone() {
            when(inbox.insert(any())).thenReturn(true);
            when(runner.run(COMMAND, SHOP)).thenReturn(Result.conflict("It is open"));

            assertThat(desk.accept(COMMAND, SHOP).getError()).isEqualTo("It is open");

            verify(inbox, never()).update(any());
            verifyNoInteractions(events, deadLetters);
        }
    }

    @Nested
    @DisplayName("refuses a command")
    class Refuses {

        private final DeadLetter letter = letter("commands");

        @Test
        @DisplayName("that it remembers, tells the application why, and leaves it to an operator")
        void refuses() {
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
        @DisplayName("that waited, under the same id")
        void refusesWaiting() {
            InboxMessage waiting = waiting();
            when(inbox.findWaitingForUpdate(SHOP.id(), "order-1")).thenReturn(Optional.of(waiting));
            when(letters.of(any(), eq("{message}"))).thenReturn(letter);

            desk.refuse(COMMAND, "{message}", SHOP, Result.conflict("It is open"));

            verify(inbox, never()).insert(any());
            verify(inbox).update(stored.capture());
            assertThat(stored.getValue()).isEqualTo(waiting.toBuilder().status(InboxStatus.REFUSED).code("conflict")
                    .reason("It is open").nextAttemptAt(null).keyHash(null).contentHash(null).build());
            verify(deadLetters).keep(letter);
        }

        @Test
        @DisplayName("only once")
        void refusesOnce() {
            when(inbox.insert(any())).thenReturn(false);

            desk.refuse(COMMAND, "{message}", null, Result.unauthorized("Who are you?"));

            verify(inbox, never()).findWaitingForUpdate(any(), any());
            verifyNoInteractions(events, deadLetters);
        }
    }

    @Nested
    @DisplayName("puts a command off")
    class PutsOff {

        @Test
        @DisplayName("and remembers until when, and what is behind it, without the key that may be an e-mail")
        void first() {
            when(inbox.insert(any())).thenReturn(true);

            assertThat(desk.putOff(COMMAND, MESSAGE, SHOP, 1, Duration.ofSeconds(10))).isTrue();

            verify(inbox).insert(stored.capture());
            assertThat(stored.getValue())
                    .returns(InboxStatus.WAITING, InboxMessage::status)
                    .returns(1, InboxMessage::waits)
                    .returns(clock.now(), InboxMessage::receivedAt)
                    .returns(clock.now().plusSeconds(10), InboxMessage::nextAttemptAt)
                    .returns(hash("ana"), InboxMessage::keyHash)
                    .returns(hash("{message}"), InboxMessage::contentHash);
            assertThat(stored.getValue().toString()).doesNotContain("ana,", "{message}");
        }

        @Test
        @DisplayName("again, and it keeps its place in front of the later ones")
        void again() {
            InboxMessage waiting = waiting();
            when(inbox.findWaitingForUpdate(SHOP.id(), "order-1")).thenReturn(Optional.of(waiting));

            assertThat(desk.putOff(COMMAND, MESSAGE, SHOP, 2, Duration.ofMinutes(1))).isTrue();

            verify(inbox).update(waiting.toBuilder().waits(2).nextAttemptAt(clock.now().plusMinutes(1)).build());
            verify(inbox, never()).insert(any());
        }

        @Test
        @DisplayName("not when somebody did it meanwhile")
        void done() {
            when(inbox.insert(any())).thenReturn(false);

            assertThat(desk.putOff(COMMAND, MESSAGE, SHOP, 1, Duration.ofSeconds(10))).isFalse();
        }

        @Test
        @DisplayName("without a key, and then nothing is behind it")
        void keyless() {
            CommandMessage keyless = new CommandMessage(null, "{message}", 0);
            when(inbox.insert(any())).thenReturn(true);

            desk.putOff(COMMAND, keyless, SHOP, 1, Duration.ofSeconds(10));

            verify(inbox).insert(stored.capture());
            assertThat(stored.getValue().keyHash()).isNull();
            assertThat(desk.waitsInFront(COMMAND, keyless, SHOP)).isZero();
            verify(inbox, never()).mostWaitsInFront(any(), any());
        }
    }

    @Nested
    @DisplayName("knows")
    class Knows {

        @Test
        @DisplayName("what is in front of a command that comes now")
        void inFrontOfNew() {
            when(inbox.mostWaitsInFront(hash("ana"), clock.now())).thenReturn(2);

            assertThat(desk.waitsInFront(COMMAND, MESSAGE, SHOP)).isEqualTo(2);
        }

        @Test
        @DisplayName("what is in front of a command that waits, which is not what came later")
        void inFrontOfWaiting() {
            InboxMessage waiting = waiting();
            when(inbox.findWaiting(SHOP.id(), "order-1")).thenReturn(Optional.of(waiting));
            when(inbox.mostWaitsInFront(hash("ana"), waiting.receivedAt())).thenReturn(1);

            assertThat(desk.waitsInFront(COMMAND, MESSAGE, SHOP)).isEqualTo(1);
        }

        @Test
        @DisplayName("a command that waits only when it is the very same one")
        void sameContent() {
            InboxMessage waiting = waiting();
            when(inbox.findWaiting(SHOP.id(), "order-1")).thenReturn(Optional.of(waiting));

            assertThat(desk.isWaiting(COMMAND, MESSAGE, SHOP)).isTrue();
            assertThat(desk.isWaiting(COMMAND, new CommandMessage("ana", "{another}", 0), SHOP))
                    .as("somebody who changed it").isFalse();
        }
    }
}
