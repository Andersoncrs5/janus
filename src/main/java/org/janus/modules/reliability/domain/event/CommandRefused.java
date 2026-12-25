package org.janus.modules.reliability.domain.event;

import org.janus.shared.domain.event.DomainEvent;

/**
 * Janus did not do what an application had asked for in a message. An operator may still do it, and then the
 * application hears that it is completed.
 *
 * @param commandId the id that the application gave its message
 * @param code      why, for programs
 * @param reason    why, for people
 */
public record CommandRefused(
        String commandId,
        String source,
        String command,
        String code,
        String reason
) implements DomainEvent {

    @Override
    public String type() {
        return "command-result.refused";
    }

    @Override
    public String subject() {
        return commandId;
    }
}
