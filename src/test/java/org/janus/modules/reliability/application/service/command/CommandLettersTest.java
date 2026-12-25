package org.janus.modules.reliability.application.service.command;

import jakarta.enterprise.event.Event;
import org.janus.modules.reliability.domain.command.Command;
import org.janus.modules.reliability.domain.event.CommandCompleted;
import org.janus.modules.reliability.domain.inbox.InboxMessage;
import org.janus.modules.reliability.domain.inbox.InboxStatus;
import org.janus.modules.reliability.port.out.InboxRepository;
import org.janus.shared.domain.deadletter.DeadLetter;
import org.janus.shared.domain.event.DomainEvent;
import org.janus.shared.domain.result.Result;
import org.janus.shared.domain.security.Caller;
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

import java.time.ZoneOffset;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.janus.modules.reliability.CommandSamples.TRACEPARENT;
import static org.janus.modules.reliability.CommandSamples.command;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("CommandLetters")
class CommandLettersTest {

    private static final Caller OPERATOR =
            Caller.builder().type(Caller.Type.SESSION).userId(UUID.randomUUID()).build();
    private static final Command COMMAND = command("door.open", "{}");
    private static final UUID DOOR = UUID.randomUUID();

    @Mock
    InboxRepository inbox;

    @Mock
    CommandReader reader;

    @Mock
    CommandRunner runner;

    @Mock
    Event<DomainEvent> events;

    @Spy
    TestClock clock = new TestClock();

    @InjectMocks
    CommandLetters letters;

    private final InboxMessage message = InboxMessage.builder().id(UUID.randomUUID()).senderId(UUID.randomUUID())
            .messageId("order-1").source(COMMAND.source()).type("door.open").status(InboxStatus.REFUSED)
            .code("conflict").reason("It is open")
            .receivedAt(TestClock.START.atOffset(ZoneOffset.UTC)).traceparent(TRACEPARENT)
            .build();

    @Test
    @DisplayName("keep the whole message, under the id that it has in the inbox")
    void describe() {
        assertThat(letters.of(message, "{message}")).isEqualTo(new DeadLetter(message.id(), "commands", "door.open",
                "order-1", "{message}", "It is open", message.receivedAt(), clock.now(), TRACEPARENT));
        assertThat(letters.name()).isEqualTo("commands");
        assertThat(letters.unreadable("?", "No CloudEvent"))
                .returns("commands", DeadLetter::queue)
                .returns("unknown", DeadLetter::type)
                .returns("?", DeadLetter::payload)
                .returns("No CloudEvent", DeadLetter::reason);
    }

    @Test
    @DisplayName("do a command for the operator who sends it again, and tell the application")
    void resend() {
        when(reader.read("{message}")).thenReturn(Result.ok(COMMAND));
        when(runner.run(COMMAND, OPERATOR)).thenReturn(Result.created(DOOR));

        assertThat(letters.resend(letters.of(message, "{message}"), OPERATOR).isSuccess()).isTrue();

        InOrder order = inOrder(runner, inbox, events);
        order.verify(runner).run(COMMAND, OPERATOR);
        order.verify(inbox).complete(message.id(), DOOR);
        order.verify(events).fire(new CommandCompleted("order-1", COMMAND.source(), "door.open", DOOR));
    }

    @Test
    @DisplayName("say why a command still cannot be done")
    void refused() {
        when(reader.read("{message}")).thenReturn(Result.ok(COMMAND));
        when(runner.run(COMMAND, OPERATOR)).thenReturn(Result.forbidden("This needs the permission doors:open"));

        assertThat(letters.resend(letters.of(message, "{message}"), OPERATOR))
                .returns(403, Result::getStatus)
                .returns("This needs the permission doors:open", Result::getError);

        verifyNoInteractions(inbox, events);
    }

    @Test
    @DisplayName("cannot do what nobody can read")
    void unreadable() {
        when(reader.read("?")).thenReturn(Result.badRequest("No CloudEvent"));

        assertThat(letters.resend(letters.unreadable("?", "No CloudEvent"), OPERATOR).getStatus()).isEqualTo(400);

        verifyNoInteractions(runner, inbox, events);
    }
}
