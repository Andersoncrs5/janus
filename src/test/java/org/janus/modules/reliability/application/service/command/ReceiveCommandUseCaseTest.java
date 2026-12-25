package org.janus.modules.reliability.application.service.command;

import org.janus.modules.reliability.domain.command.Command;
import org.janus.shared.domain.deadletter.DeadLetter;
import org.janus.shared.domain.deadletter.DeadLetters;
import org.janus.shared.domain.result.Result;
import org.janus.shared.domain.security.Caller;
import org.janus.shared.infrastructure.observability.DeliveryMetrics;
import org.janus.shared.infrastructure.observability.DeliveryMetrics.Outcome;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.janus.modules.reliability.CommandSamples.command;
import static org.janus.modules.reliability.DeadLetterSamples.letter;
import static org.mockito.ArgumentMatchers.any;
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

    @InjectMocks
    ReceiveCommandUseCase useCase;

    @Captor
    ArgumentCaptor<Result<?>> refusal;

    @Test
    @DisplayName("does what an application asks for")
    void accepts() {
        when(reader.read("{message}")).thenReturn(Result.ok(COMMAND));
        when(desk.accept(COMMAND, SHOP)).thenReturn(Result.ok());

        useCase.execute("{message}", SHOP);

        verify(desk, never()).refuse(any(), any(), any(), any());
        verify(deliveries).count("commands", Outcome.DELIVERED);
    }

    @Test
    @DisplayName("refuses what cannot be done, after everything that it did was undone")
    void refuses() {
        Result<Void> taken = Result.conflict("It is open");
        when(reader.read("{message}")).thenReturn(Result.ok(COMMAND));
        when(desk.accept(COMMAND, SHOP)).thenReturn(taken);

        useCase.execute("{message}", SHOP);

        InOrder order = inOrder(desk, deliveries);
        order.verify(desk).accept(COMMAND, SHOP);
        order.verify(desk).refuse(COMMAND, "{message}", SHOP, taken);
        order.verify(deliveries).count("commands", Outcome.REFUSED);
    }

    @Test
    @DisplayName("lets a command that came before go")
    void duplicate() {
        when(reader.read("{message}")).thenReturn(Result.ok(COMMAND));
        when(desk.accept(COMMAND, SHOP)).thenReturn(CommandDesk.duplicate());

        useCase.execute("{message}", SHOP);

        verify(desk, never()).refuse(any(), any(), any(), any());
        verifyNoInteractions(deadLetters, deliveries);
    }

    @Test
    @DisplayName("does nothing for who it does not know")
    void stranger() {
        when(reader.read("{message}")).thenReturn(Result.ok(COMMAND));

        useCase.execute("{message}", null);

        verify(desk, never()).accept(any(), any());
        verify(desk).refuse(eq(COMMAND), eq("{message}"), isNull(), refusal.capture());
        assertThat(refusal.getValue()).returns(401, Result::getStatus).returns("invalid_token", Result::getCode);
    }

    @Test
    @DisplayName("leaves a message that nobody can read to an operator")
    void unreadable() {
        DeadLetter letter = letter("commands");
        when(reader.read("?")).thenReturn(Result.badRequest("The message is no CloudEvent in JSON"));
        when(letters.unreadable("?", "The message is no CloudEvent in JSON")).thenReturn(letter);

        useCase.execute("?", SHOP);

        verify(deadLetters).keep(letter);
        verify(deliveries).count("commands", Outcome.REFUSED);
        verifyNoInteractions(desk);
    }

    @Test
    @DisplayName("gives up a command that always fails, and says nothing about the error to the application")
    void givesUp() {
        when(reader.read("{message}")).thenReturn(Result.ok(COMMAND));

        useCase.giveUp("{message}", SHOP);

        verify(desk).refuse(eq(COMMAND), eq("{message}"), eq(SHOP), refusal.capture());
        assertThat(refusal.getValue()).returns(500, Result::getStatus)
                .returns("Something went wrong in Janus", Result::getError);
        verify(deliveries).count("commands", Outcome.GIVEN_UP);
    }
}
