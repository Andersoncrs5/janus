package org.janus.modules.reliability.application.service.command;

import jakarta.annotation.Nullable;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Event;
import lombok.RequiredArgsConstructor;
import org.janus.modules.reliability.domain.event.CommandCompleted;
import org.janus.modules.reliability.domain.inbox.InboxMessage;
import org.janus.modules.reliability.port.out.InboxRepository;
import org.janus.shared.domain.deadletter.DeadLetter;
import org.janus.shared.domain.deadletter.DeadLetterQueue;
import org.janus.shared.domain.event.DomainEvent;
import org.janus.shared.domain.result.Result;
import org.janus.shared.domain.security.Caller;
import org.janus.shared.infrastructure.observability.RequestTrace;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * The commands that Janus did not do. An operator who sends one again does it in their own name, so it needs what they
 * may do and not what the application may.
 */
@ApplicationScoped
@RequiredArgsConstructor
public class CommandLetters implements DeadLetterQueue {

    static final String QUEUE = "commands";

    private static final String UNKNOWN = "unknown";

    private final InboxRepository inbox;
    private final CommandReader reader;
    private final CommandRunner runner;
    private final Event<DomainEvent> events;
    private final Clock clock;

    DeadLetter of(InboxMessage message, String original) {
        return new DeadLetter(message.id(), QUEUE, message.type(), message.messageId(), original,
                message.reason(), message.receivedAt(), OffsetDateTime.now(clock), message.traceparent());
    }

    DeadLetter unreadable(@Nullable String original, String reason) {
        OffsetDateTime now = OffsetDateTime.now(clock);
        return new DeadLetter(UUID.randomUUID(), QUEUE, UNKNOWN, null, String.valueOf(original), reason, now, now,
                RequestTrace.current());
    }

    @Override
    public String name() {
        return QUEUE;
    }

    @Override
    public Result<Void> resend(DeadLetter letter, Caller operator) {
        return reader.read(letter.payload())
                .flatMap(command -> runner.run(command, operator).flatMap(resultId -> {
                    inbox.complete(letter.id(), resultId);
                    events.fire(new CommandCompleted(command.id(), command.source(), command.type(), resultId));
                    return Result.ok();
                }));
    }
}
