package org.janus.modules.reliability.domain.event;

import org.janus.shared.domain.event.DomainEvent;

import java.util.UUID;

/**
 * Janus did what an application had asked for in a message.
 *
 * @param commandId the id that the application gave its message
 * @param resultId  what the command was done to, such as the new user
 */
public record CommandCompleted(String commandId, String source, String command, UUID resultId) implements DomainEvent {

    @Override
    public String type() {
        return "command-result.completed";
    }

    @Override
    public String subject() {
        return commandId;
    }
}
