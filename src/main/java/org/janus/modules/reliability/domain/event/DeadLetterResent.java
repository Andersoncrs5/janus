package org.janus.modules.reliability.domain.event;

import org.janus.shared.domain.event.InternalEvent;

import java.util.UUID;

/**
 * An operator put something that Janus had given up in its queue again.
 */
public record DeadLetterResent(UUID letterId, String queue, String letterType) implements InternalEvent {

    @Override
    public String type() {
        return "dead-letter.resent";
    }

    @Override
    public String subject() {
        return letterId.toString();
    }
}
