package org.janus.modules.reliability.application.service.command;

import jakarta.annotation.Nullable;
import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.janus.modules.reliability.domain.command.Command;
import org.janus.modules.reliability.domain.command.CommandMessage;
import org.janus.modules.reliability.domain.command.CommandOutcome;
import org.janus.modules.reliability.domain.command.CommandTopics;
import org.janus.modules.reliability.port.in.command.IReceiveCommandUseCase;
import org.janus.shared.domain.deadletter.DeadLetters;
import org.janus.shared.domain.result.Result;
import org.janus.shared.domain.security.Caller;
import org.janus.shared.domain.validations.Texts;
import org.janus.shared.infrastructure.observability.DeliveryMetrics;
import org.janus.shared.infrastructure.observability.DeliveryMetrics.Outcome;
import org.janus.shared.infrastructure.web.Problem;

/**
 * Not a transaction: what a refused command did is undone before Janus notes the refusal.
 */
@Slf4j
@ApplicationScoped
@RequiredArgsConstructor
public class ReceiveCommandUseCase implements IReceiveCommandUseCase {

    private static final String FAILED = "Something went wrong in Janus";
    private static final int SERVER_ERROR = 500;

    private final CommandReader reader;
    private final CommandDesk desk;
    private final CommandLetters letters;
    private final DeadLetters deadLetters;
    private final CommandTopics topics;
    private final DeliveryMetrics deliveries;

    @Override
    public CommandOutcome execute(CommandMessage message, @Nullable Caller sender) {
        Result<Command> read = reader.read(message.content());
        if (read.isFailure()) {
            String reason = Refusals.reasonOf(read);
            deadLetters.keep(letters.unreadable(message.content(), reason));
            deliveries.count(CommandLetters.QUEUE, Outcome.REFUSED);
            return CommandOutcome.dead(reason);
        }
        Command command = read.getData();
        if (sender == null) {
            Result<Void> unknown = Result.unauthorized("The token of the application is missing or does not work");
            return refuse(command, message, null, unknown.withCode(Problem.INVALID_TOKEN));
        }
        int inFront = desk.waitsInFront(command, message, sender);
        int behind = Math.max(message.waits() + 1, inFront);
        if (inFront > 0 && topics.hasWait(behind)) {
            return putOff(command, message, sender, behind, "An earlier command with the same key waits");
        }
        return attempt(command, message, sender);
    }

    @Override
    public boolean isWaiting(CommandMessage message, Caller sender) {
        Result<Command> command = reader.read(message.content());
        return command.isSuccess() && desk.isWaiting(command.getData(), message, sender);
    }

    private CommandOutcome attempt(Command command, CommandMessage message, Caller sender) {
        Result<Void> answer = answerOf(command, message, sender);
        if (answer.isSuccess()) {
            deliveries.count(CommandLetters.QUEUE, Outcome.DELIVERED);
            return CommandOutcome.answered();
        }
        if (CommandDesk.DUPLICATE.equals(answer.getCode())) {
            return CommandOutcome.answered();
        }
        if (answer.getStatus() < SERVER_ERROR) {
            return refuse(command, message, sender, answer);
        }
        int next = message.waits() + 1;
        if (topics.hasWait(next)) {
            return putOff(command, message, sender, next, FAILED);
        }
        desk.refuse(command, message.content(), sender, answer);
        deliveries.count(CommandLetters.QUEUE, Outcome.GIVEN_UP);
        return CommandOutcome.dead(FAILED);
    }

    private Result<Void> answerOf(Command command, CommandMessage message, Caller sender) {
        try {
            return desk.accept(command, sender);
        } catch (RuntimeException problem) {
            log.warn("The command {} {} failed after {} waits", Texts.forLog(command.type()),
                    Texts.forLog(command.id()), message.waits(), problem);
            return Result.failure(FAILED, SERVER_ERROR);
        }
    }

    private CommandOutcome putOff(Command command, CommandMessage message, Caller sender, int wait, String reason) {
        if (!desk.putOff(command, message, sender, wait, topics.lengthOf(wait))) {
            return CommandOutcome.answered();
        }
        deliveries.count(CommandLetters.QUEUE, Outcome.POSTPONED);
        return CommandOutcome.waits(wait, reason);
    }

    private CommandOutcome refuse(Command command, CommandMessage message, @Nullable Caller sender, Result<?> refusal) {
        desk.refuse(command, message.content(), sender, refusal);
        deliveries.count(CommandLetters.QUEUE, Outcome.REFUSED);
        return CommandOutcome.answered();
    }
}
