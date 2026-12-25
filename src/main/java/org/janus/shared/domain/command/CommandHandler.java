package org.janus.shared.domain.command;

import org.janus.shared.domain.result.Result;
import org.janus.shared.domain.security.Caller;

import java.util.UUID;
import java.util.function.BiFunction;

/**
 * Does what an application asks for in a message, instead of calling the API.
 *
 * @param type       of the command, such as {@code user.create}
 * @param permission that who sends it needs, the same as in the API
 * @param dataType   what the command has to say. It is validated before
 * @param work       does it for the caller, in the transaction that is open, and answers with the id of what it did it
 *                   to
 */
public record CommandHandler<T>(
        String type,
        String permission,
        Class<T> dataType,
        BiFunction<T, Caller, Result<UUID>> work
) {

    public Result<UUID> handle(Object data, Caller caller) {
        return work.apply(dataType.cast(data), caller);
    }
}
