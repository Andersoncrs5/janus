package org.janus.modules.reliability.application.service.command;

import jakarta.annotation.Nullable;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Event;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.janus.modules.reliability.domain.command.Command;
import org.janus.modules.reliability.domain.event.CommandCompleted;
import org.janus.modules.reliability.domain.event.CommandRefused;
import org.janus.modules.reliability.domain.inbox.InboxMessage;
import org.janus.modules.reliability.domain.inbox.InboxStatus;
import org.janus.modules.reliability.port.out.InboxRepository;
import org.janus.shared.domain.deadletter.DeadLetters;
import org.janus.shared.domain.event.DomainEvent;
import org.janus.shared.domain.result.Result;
import org.janus.shared.domain.security.Caller;
import org.janus.shared.infrastructure.observability.RequestTrace;
import org.janus.shared.infrastructure.persistence.tx.ResultTransaction;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * Does each command once, and tells the application how it went.
 */
@ApplicationScoped
@RequiredArgsConstructor
public class CommandDesk {

    static final String DUPLICATE = "duplicate";

    private final InboxRepository inbox;
    private final CommandRunner runner;
    private final CommandLetters letters;
    private final DeadLetters deadLetters;
    private final Event<DomainEvent> events;
    private final Clock clock;

    static Result<Void> duplicate() {
        return Result.<Void>conflict("The command came before").withCode(DUPLICATE);
    }

    /**
     * Undoes everything when the command cannot be done, also what remembers it.
     */
    @ResultTransaction
    public Result<Void> accept(Command command, Caller sender) {
        InboxMessage message = new InboxMessage(UUID.randomUUID(), sender.id(), command.id(), command.source(),
                command.type(), InboxStatus.COMPLETED, null, null, null, OffsetDateTime.now(clock),
                RequestTrace.current());
        if (!inbox.insert(message)) {
            return duplicate();
        }
        return runner.run(command, sender).flatMap(resultId -> {
            inbox.complete(message.id(), resultId);
            events.fire(new CommandCompleted(command.id(), command.source(), command.type(), resultId));
            return Result.ok();
        });
    }

    /**
     * @param original what came, which an operator may send again
     */
    @Transactional
    public void refuse(Command command, String original, @Nullable Caller sender, Result<?> refusal) {
        String code = Refusals.codeOf(refusal);
        String reason = Refusals.reasonOf(refusal);
        InboxMessage message = new InboxMessage(UUID.randomUUID(), sender == null ? null : sender.id(), command.id(),
                command.source(), command.type(), InboxStatus.REFUSED, null, code, reason, OffsetDateTime.now(clock),
                RequestTrace.current());
        if (inbox.insert(message)) {
            deadLetters.keep(letters.of(message, original));
            events.fire(new CommandRefused(command.id(), command.source(), command.type(), code, reason));
        }
    }
}
