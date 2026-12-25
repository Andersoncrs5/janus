package org.janus.modules.reliability.application.service.command;

import org.janus.modules.reliability.domain.command.Command;
import org.janus.modules.reliability.domain.command.CommandMessage;
import org.janus.modules.reliability.domain.command.CommandOutcome;
import org.janus.modules.reliability.domain.command.CommandTopics;
import org.janus.shared.domain.deadletter.DeadLetter;
import org.janus.shared.domain.deadletter.DeadLetters;
import org.janus.shared.domain.result.Result;
import org.janus.shared.domain.security.Caller;
import org.janus.shared.infrastructure.observability.DeliveryMetrics;
import org.janus.shared.infrastructure.observability.DeliveryMetrics.Outcome;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Duration;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.janus.modules.reliability.CommandSamples.command;
import static org.janus.modules.reliability.DeadLetterSamples.letter;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("ReceiveCommandUseCase")
class ReceiveCommandUseCaseTest {

    private static final Caller SHOP =
            Caller.builder().type(Caller.Type.APPLICATION).applicationId(UUID.randomUUID()).build();
    private static final Command COMMAND = command("door.open", "{}");
    private static final CommandMessage NEW = new CommandMessage("ana", "{message}", 0);
    private static final String FAILED = "Something went wrong in Janus";

    @Mock
    CommandReader reader;

    @Mock
    CommandDesk desk;

    @Mock
    CommandLetters letters;

    @Mock
    DeadLetters deadLetters;

    @Mock
    DeliveryMetrics deliveries;

    @Spy
    CommandTopics topics = new CommandTopics(List.of("retry_10000", "retry_60000"), "dlt");

    @InjectMocks
    ReceiveCommandUseCase useCase;

    @Captor
    ArgumentCaptor<Result<?>> refusal;

    private static CommandMessage waited(int waits) {
        return new CommandMessage("ana", "{message}", waits);
    }

    private void isReadable() {
        when(reader.read("{message}")).thenReturn(Result.ok(COMMAND));
    }

    @Nested
    @DisplayName("Janus answers")
    class Answers {

        @Test
        @DisplayName("what it did for an application")
        void accepts() {
            isReadable();
            when(desk.accept(COMMAND, SHOP)).thenReturn(Result.ok());

            assertThat(useCase.execute(NEW, SHOP)).isEqualTo(CommandOutcome.answered());

            verify(desk, never()).refuse(any(), any(), any(), any());
            verify(deliveries).count("commands", Outcome.DELIVERED);
        }

        @Test
        @DisplayName("why it cannot be done, after everything that it did was undone")
        void refuses() {
            Result<Void> taken = Result.conflict("It is open");
            isReadable();
            when(desk.accept(COMMAND, SHOP)).thenReturn(taken);

            assertThat(useCase.execute(NEW, SHOP)).isEqualTo(CommandOutcome.answered());

            InOrder order = inOrder(desk, deliveries);
            order.verify(desk).accept(COMMAND, SHOP);
            order.verify(desk).refuse(COMMAND, "{message}", SHOP, taken);
            order.verify(deliveries).count("commands", Outcome.REFUSED);
        }

        @Test
        @DisplayName("nothing to a command that came before")
        void duplicate() {
            isReadable();
            when(desk.accept(COMMAND, SHOP)).thenReturn(CommandDesk.duplicate());

            assertThat(useCase.execute(NEW, SHOP)).isEqualTo(CommandOutcome.answered());

            verify(desk, never()).refuse(any(), any(), any(), any());
            verifyNoInteractions(deadLetters, deliveries);
        }

        @Test
        @DisplayName("who it does not know that their token does not work")
        void stranger() {
            isReadable();

            assertThat(useCase.execute(NEW, null)).isEqualTo(CommandOutcome.answered());

            verify(desk, never()).accept(any(), any());
            verify(desk).refuse(eq(COMMAND), eq("{message}"), isNull(), refusal.capture());
            assertThat(refusal.getValue()).returns(401, Result::getStatus).returns("invalid_token", Result::getCode);
        }

        @Test
        @DisplayName("nobody when it cannot read the message, which an operator finds")
        void unreadable() {
            DeadLetter letter = letter("commands");
            when(reader.read("?")).thenReturn(Result.badRequest("The message is no CloudEvent in JSON"));
            when(letters.unreadable("?", "The message is no CloudEvent in JSON")).thenReturn(letter);

            assertThat(useCase.execute(new CommandMessage(null, "?", 0), SHOP))
                    .isEqualTo(CommandOutcome.dead("The message is no CloudEvent in JSON"));

            verify(deadLetters).keep(letter);
            verify(deliveries).count("commands", Outcome.REFUSED);
            verifyNoInteractions(desk);
        }
    }

    @Nested
    @DisplayName("When something is wrong with Janus")
    class Failures {

        @BeforeEach
        void setUp() {
            isReadable();
        }

        @ParameterizedTest(name = "wait {1} after {0}")
        @CsvSource({"0, 1, PT10S", "1, 2, PT1M"})
        @DisplayName("the command waits, each time for longer: ")
        void waits(int before, int next, Duration length) {
            when(desk.accept(COMMAND, SHOP)).thenThrow(new IllegalStateException("A bug"));
            when(desk.putOff(COMMAND, waited(before), SHOP, next, length)).thenReturn(true);

            assertThat(useCase.execute(waited(before), SHOP)).isEqualTo(CommandOutcome.waits(next, FAILED));

            verify(desk, never()).refuse(any(), any(), any(), any());
            verify(deliveries).count("commands", Outcome.POSTPONED);
        }

        @Test
        @DisplayName("an answer that says so is as good as an exception")
        void unavailable() {
            when(desk.accept(COMMAND, SHOP)).thenReturn(Result.failure("Too busy", 503));
            when(desk.putOff(COMMAND, NEW, SHOP, 1, Duration.ofSeconds(10))).thenReturn(true);

            assertThat(useCase.execute(NEW, SHOP)).isEqualTo(CommandOutcome.waits(1, FAILED));
        }

        @Test
        @DisplayName("the command dies after the last wait, and the application hears nothing about the error")
        void givesUp() {
            when(desk.accept(COMMAND, SHOP)).thenThrow(new IllegalStateException("A bug"));

            assertThat(useCase.execute(waited(2), SHOP)).isEqualTo(CommandOutcome.dead(FAILED));

            verify(desk, never()).putOff(any(), any(), any(), anyInt(), any());
            verify(desk).refuse(eq(COMMAND), eq("{message}"), eq(SHOP), refusal.capture());
            assertThat(refusal.getValue()).returns(500, Result::getStatus).returns(FAILED, Result::getError);
            verify(deliveries).count("commands", Outcome.GIVEN_UP);
        }

        @Test
        @DisplayName("the command does not wait when another instance did it meanwhile")
        void doneMeanwhile() {
            when(desk.accept(COMMAND, SHOP)).thenThrow(new IllegalStateException("The connection is gone"));
            when(desk.putOff(COMMAND, NEW, SHOP, 1, Duration.ofSeconds(10))).thenReturn(false);

            assertThat(useCase.execute(NEW, SHOP)).isEqualTo(CommandOutcome.answered());

            verifyNoInteractions(deliveries);
        }

        @Test
        @DisplayName("who called hears when Janus cannot even note that the command waits")
        void databaseOut() {
            IllegalStateException out = new IllegalStateException("The database is out");
            when(desk.accept(COMMAND, SHOP)).thenThrow(out);
            when(desk.putOff(any(), any(), any(), anyInt(), any())).thenThrow(out);

            assertThatThrownBy(() -> useCase.execute(NEW, SHOP)).isSameAs(out);
        }
    }

    @Nested
    @DisplayName("Behind an earlier command with the same key that waits")
    class Order {

        @BeforeEach
        void setUp() {
            isReadable();
        }

        @ParameterizedTest(name = "{0} waits until now, and {1} of the one in front: to wait {2}")
        @CsvSource({"0, 1, 1", "0, 2, 2", "1, 2, 2", "1, 1, 2"})
        @DisplayName("a command goes where that one is, without an attempt: ")
        void follows(int waits, int inFront, int next) {
            when(desk.waitsInFront(COMMAND, waited(waits), SHOP)).thenReturn(inFront);
            when(desk.putOff(COMMAND, waited(waits), SHOP, next, topics.lengthOf(next))).thenReturn(true);

            assertThat(useCase.execute(waited(waits), SHOP))
                    .isEqualTo(CommandOutcome.waits(next, "An earlier command with the same key waits"));

            verify(desk, never()).accept(any(), any());
        }

        @Test
        @DisplayName("a command does not wait forever")
        void ends() {
            when(desk.waitsInFront(COMMAND, waited(2), SHOP)).thenReturn(2);
            when(desk.accept(COMMAND, SHOP)).thenReturn(Result.ok());

            assertThat(useCase.execute(waited(2), SHOP)).isEqualTo(CommandOutcome.answered());
        }
    }

    @Nested
    @DisplayName("A command waits")
    class Waiting {

        @ParameterizedTest
        @ValueSource(booleans = {true, false})
        @DisplayName("when the inbox says so: ")
        void waits(boolean isWaiting) {
            isReadable();
            when(desk.isWaiting(COMMAND, NEW, SHOP)).thenReturn(isWaiting);

            assertThat(useCase.isWaiting(NEW, SHOP)).isEqualTo(isWaiting);
        }

        @Test
        @DisplayName("never when nobody can read it")
        void unreadable() {
            when(reader.read("{message}")).thenReturn(Result.badRequest("?"));

            assertThat(useCase.isWaiting(NEW, SHOP)).isFalse();
            verifyNoInteractions(desk);
        }
    }
}
