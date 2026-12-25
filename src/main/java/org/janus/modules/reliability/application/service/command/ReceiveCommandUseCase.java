package org.janus.modules.reliability.application.service.command;

import jakarta.annotation.Nullable;
import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.reliability.domain.command.Command;
import org.janus.modules.reliability.port.in.command.IReceiveCommandUseCase;
import org.janus.shared.domain.deadletter.DeadLetters;
import org.janus.shared.domain.result.Result;
import org.janus.shared.domain.security.Caller;
import org.janus.shared.infrastructure.observability.DeliveryMetrics;
import org.janus.shared.infrastructure.observability.DeliveryMetrics.Outcome;
import org.janus.shared.infrastructure.web.Problem;

/**
 * Not a transaction: what a refused command did is undone before Janus notes the refusal.
 */
@ApplicationScoped
@RequiredArgsConstructor
public class ReceiveCommandUseCase implements IReceiveCommandUseCase {

    private final CommandReader reader;
    private final CommandDesk desk;
    private final CommandLetters letters;
    private final DeadLetters deadLetters;
    private final DeliveryMetrics deliveries;

    @Override
    public void execute(@Nullable String message, @Nullable Caller sender) {
        Command command = read(message);
        if (command == null) {
            return;
        }
        if (sender == null) {
            Result<Void> unknown = Result.unauthorized("The token of the application is missing or does not work");
            refuse(command, message, null, unknown.withCode(Problem.INVALID_TOKEN), Outcome.REFUSED);
            return;
        }
        Result<Void> answer = desk.accept(command, sender);
        if (answer.isSuccess()) {
            deliveries.count(CommandLetters.QUEUE, Outcome.DELIVERED);
        } else if (!CommandDesk.DUPLICATE.equals(answer.getCode())) {
            refuse(command, message, sender, answer, Outcome.REFUSED);
        }
    }

    @Override
    public void giveUp(@Nullable String message, @Nullable Caller sender) {
        Command command = read(message);
        if (command != null) {
            refuse(command, message, sender, Result.failure("Something went wrong in Janus", 500), Outcome.GIVEN_UP);
        }
    }

    /**
     * @return {@code null} when nobody can read the message, which goes to the dead letters
     */
    private @Nullable Command read(@Nullable String message) {
        Result<Command> command = reader.read(message);
        if (command.isFailure()) {
            deadLetters.keep(letters.unreadable(message, Refusals.reasonOf(command)));
            deliveries.count(CommandLetters.QUEUE, Outcome.REFUSED);
        }
        return command.getData();
    }

    private void refuse(Command command, String message, @Nullable Caller sender, Result<?> refusal, Outcome outcome) {
        desk.refuse(command, message, sender, refusal);
        deliveries.count(CommandLetters.QUEUE, outcome);
    }
}
