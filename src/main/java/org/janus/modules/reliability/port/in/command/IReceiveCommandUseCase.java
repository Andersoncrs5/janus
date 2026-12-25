package org.janus.modules.reliability.port.in.command;

import jakarta.annotation.Nullable;
import org.janus.shared.domain.security.Caller;

public interface IReceiveCommandUseCase {

    /**
     * Does what a message asks for, once, however often it comes. What cannot be done goes to the dead letters.
     *
     * @param message what came, a CloudEvent in JSON if all is well
     * @param sender  the application, {@code null} when nobody knows who sent it
     * @throws RuntimeException when something is wrong with Janus, such as a database that is out. Nothing was done
     *                          then
     */
    void execute(@Nullable String message, @Nullable Caller sender);

    /**
     * Leaves a message that always fails to an operator.
     */
    void giveUp(@Nullable String message, @Nullable Caller sender);
}
