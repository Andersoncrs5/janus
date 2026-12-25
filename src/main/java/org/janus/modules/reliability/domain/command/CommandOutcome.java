package org.janus.modules.reliability.domain.command;

import jakarta.annotation.Nullable;

/**
 * What becomes of a message.
 *
 * @param nextWait which one it is, from one
 * @param reason   why Janus did not do it
 */
public record CommandOutcome(State state, int nextWait, @Nullable String reason) {

    public enum State {
        /**
         * The application hears how it went, and Kafka may forget the message.
         */
        ANSWERED,
        /**
         * Janus tries again later.
         */
        WAITS,
        /**
         * Nobody can do it.
         */
        DEAD
    }

    public static CommandOutcome answered() {
        return new CommandOutcome(State.ANSWERED, 0, null);
    }

    public static CommandOutcome waits(int nextWait, String reason) {
        return new CommandOutcome(State.WAITS, nextWait, reason);
    }

    public static CommandOutcome dead(String reason) {
        return new CommandOutcome(State.DEAD, 0, reason);
    }
}
