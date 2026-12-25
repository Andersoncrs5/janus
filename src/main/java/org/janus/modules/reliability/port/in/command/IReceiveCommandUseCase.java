package org.janus.modules.reliability.port.in.command;

import jakarta.annotation.Nullable;
import org.janus.modules.reliability.domain.command.CommandMessage;
import org.janus.modules.reliability.domain.command.CommandOutcome;
import org.janus.shared.domain.security.Caller;

public interface IReceiveCommandUseCase {

    /**
     * Does what a message asks for, once, however often it comes. What the application may not do or asks for in the
     * wrong way goes to the dead letters. What goes wrong in Janus waits, and those behind it with the same key too.
     *
     * @param sender the application, {@code null} when nobody knows who sent it
     * @throws RuntimeException when Janus cannot even remember that the message waits, such as when the database is
     *                          out. Nothing was done then
     */
    CommandOutcome execute(CommandMessage message, @Nullable Caller sender);

    /**
     * A command may wait for longer than the token of the application works.
     *
     * @return whether the token of the sender worked when the message came, and Janus wants to try it again
     */
    boolean isWaiting(CommandMessage message, Caller sender);
}
