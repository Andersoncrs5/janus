package org.janus.modules.reliability.application.service.command;

import jakarta.annotation.Nullable;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Event;
import lombok.RequiredArgsConstructor;
import org.janus.modules.reliability.domain.command.Command;
import org.janus.modules.reliability.domain.command.CommandMessage;
import org.janus.modules.reliability.domain.event.CommandCompleted;
import org.janus.modules.reliability.domain.event.CommandRefused;
import org.janus.modules.reliability.domain.inbox.InboxMessage;
import org.janus.modules.reliability.domain.inbox.InboxStatus;
import org.janus.modules.reliability.port.out.InboxRepository;
import org.janus.shared.domain.deadletter.DeadLetters;
import org.janus.shared.domain.event.DomainEvent;
import org.janus.shared.domain.result.Result;
import org.janus.shared.domain.security.Caller;
import org.janus.shared.domain.security.Hashes;
import org.janus.shared.infrastructure.observability.RequestTrace;
import org.janus.shared.infrastructure.persistence.tx.ResultTransaction;

import java.time.Clock;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.HexFormat;
import java.util.Optional;
import java.util.UUID;

/**
 * Does each command once, in order, and tells the application how it went.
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
        InboxMessage message = inbox.findWaitingForUpdate(sender.id(), command.id())
                .orElseGet(() -> arrived(command, sender, InboxStatus.COMPLETED).build());
        if (message.status() != InboxStatus.WAITING && !inbox.insert(message)) {
            return duplicate();
        }
        return runner.run(command, sender).flatMap(resultId -> {
            inbox.update(settled(message).status(InboxStatus.COMPLETED).resultId(resultId).build());
            events.fire(new CommandCompleted(command.id(), command.source(), command.type(), resultId));
            return Result.ok();
        });
    }

    /**
     * @param original what came, which an operator may send again
     */
    @ResultTransaction
    public void refuse(Command command, String original, @Nullable Caller sender, Result<?> refusal) {
        String code = Refusals.codeOf(refusal);
        String reason = Refusals.reasonOf(refusal);
        Optional<InboxMessage> waiting = sender == null
                ? Optional.empty()
                : inbox.findWaitingForUpdate(sender.id(), command.id());
        InboxMessage message = waiting.map(CommandDesk::settled)
                .orElseGet(() -> arrived(command, sender, InboxStatus.REFUSED))
                .status(InboxStatus.REFUSED).code(code).reason(reason)
                .build();
        if (waiting.isPresent()) {
            inbox.update(message);
        } else if (!inbox.insert(message)) {
            return;
        }
        deadLetters.keep(letters.of(message, original));
        events.fire(new CommandRefused(command.id(), command.source(), command.type(), code, reason));
    }

    /**
     * Puts a command off. Those that come later with the same key wait behind it.
     *
     * @param wait which one it is, from one
     * @return whether it is still to be done
     */
    @ResultTransaction
    public boolean putOff(Command command, CommandMessage original, Caller sender, int wait, Duration length) {
        Optional<InboxMessage> waiting = inbox.findWaitingForUpdate(sender.id(), command.id());
        InboxMessage message = waiting.map(InboxMessage::toBuilder)
                .orElseGet(() -> arrived(command, sender, InboxStatus.WAITING))
                .waits(wait)
                .nextAttemptAt(OffsetDateTime.now(clock).plus(length))
                .keyHash(original.key() == null ? null : hash(original.key()))
                .contentHash(hash(original.content()))
                .build();
        if (waiting.isPresent()) {
            inbox.update(message);
            return true;
        }
        return inbox.insert(message);
    }

    /**
     * @return how often the commands with the same key that came before this one had to wait, zero when there are none
     */
    public int waitsInFront(Command command, CommandMessage original, Caller sender) {
        if (original.key() == null) {
            return 0;
        }
        OffsetDateTime cameAt = inbox.findWaiting(sender.id(), command.id())
                .map(InboxMessage::receivedAt)
                .orElseGet(() -> OffsetDateTime.now(clock));
        return inbox.mostWaitsInFront(hash(original.key()), cameAt);
    }

    /**
     * @return whether Janus took this very command from the application before, and wants to try it again
     */
    public boolean isWaiting(Command command, CommandMessage original, Caller sender) {
        return inbox.findWaiting(sender.id(), command.id())
                .filter(waiting -> hash(original.content()).equals(waiting.contentHash()))
                .isPresent();
    }

    private InboxMessage.InboxMessageBuilder arrived(Command command, @Nullable Caller sender, InboxStatus status) {
        return InboxMessage.builder()
                .id(UUID.randomUUID())
                .senderId(sender == null ? null : sender.id())
                .messageId(command.id())
                .source(command.source())
                .type(command.type())
                .status(status)
                .receivedAt(OffsetDateTime.now(clock))
                .traceparent(RequestTrace.current());
    }

    private static InboxMessage.InboxMessageBuilder settled(InboxMessage message) {
        return message.toBuilder().nextAttemptAt(null).keyHash(null).contentHash(null);
    }

    private static String hash(@Nullable String text) {
        return HexFormat.of().formatHex(Hashes.sha256(String.valueOf(text)));
    }
}
