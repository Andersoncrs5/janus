package org.janus.modules.reliability.domain.event;

import org.janus.shared.domain.event.InternalEvent;

import java.util.List;

/**
 * Some messages could not be delivered, and nobody knows about it yet.
 *
 * @param queues where they are from
 */
public record DeadLettersFound(long howMany, List<String> queues) implements InternalEvent {

    /**
     * What the operators read. An e-mail with this subject that cannot be delivered must not cause another one.
     */
    public static final String NEWS = "Something could not be delivered";

    @Override
    public String type() {
        return "dead-letter.found";
    }

    @Override
    public String subject() {
        return "dead-letters";
    }
}
