package org.janus.modules.reliability.application.service.command;

import io.quarkus.arc.All;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.validation.Validator;
import org.janus.modules.reliability.domain.command.Command;
import org.janus.shared.domain.command.CommandHandler;
import org.janus.shared.domain.command.Commands;
import org.janus.shared.domain.result.FieldError;
import org.janus.shared.domain.result.Result;
import org.janus.shared.domain.security.Caller;
import org.janus.shared.infrastructure.json.StrictJson;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Does commands, for who is allowed to.
 */
@ApplicationScoped
public class CommandRunner {

    private final Map<String, CommandHandler<?>> handlers;
    private final StrictJson json;
    private final Validator validator;

    @Inject
    public CommandRunner(@All List<Commands> commands, StrictJson json, Validator validator) {
        this.handlers = commands.stream()
                .flatMap(module -> module.handlers().stream())
                .collect(Collectors.toMap(CommandHandler::type, Function.identity()));
        this.json = json;
        this.validator = validator;
    }

    /**
     * Joins the transaction that is open.
     *
     * @return the id of what the command was done to
     */
    public Result<UUID> run(Command command, Caller caller) {
        CommandHandler<?> handler = handlers.get(command.type());
        if (handler == null) {
            return Result.<UUID>badRequest("There is no command " + command.type()).withCode("unknown_command");
        }
        if (!caller.can(handler.permission())) {
            return Result.forbidden("This needs the permission " + handler.permission());
        }
        Result<?> read = json.read(command.data(), handler.dataType());
        if (read.isFailure()) {
            return Result.<UUID>invalid("The data of " + command.type() + " cannot be read", read.getFieldErrors())
                    .withCode("invalid_data");
        }
        Object data = read.getData();
        List<FieldError> errors = Refusals.errorsOf(validator.validate(data));
        if (!errors.isEmpty()) {
            return Result.invalid("The data of " + command.type() + " has invalid fields", errors);
        }
        return handler.handle(data, caller);
    }
}
