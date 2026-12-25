package org.janus.modules.reliability.domain.event;

import org.janus.shared.domain.event.InternalEvent;

import java.util.UUID;

/**
 * An operator threw something that Janus had given up away.
 */
public record DeadLetterDiscarded(UUID letterId, String queue, String letterType) implements InternalEvent {

    @Override
    public String type() {
        return "dead-letter.discarded";
    }

    @Override
    public String subject() {
        return letterId.toString();
    }
}
