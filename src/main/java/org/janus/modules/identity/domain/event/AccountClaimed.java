package org.janus.modules.identity.domain.event;

import java.util.UUID;

/**
 * Somebody showed for the first time that the mailbox of the account is theirs, and chose the password. Whatever let
 * people in before may be of somebody else, who opened the account with an e-mail that was not theirs.
 */
public record AccountClaimed(UUID userId) implements UserEvent {

    @Override
    public String type() {
        return "user.claimed";
    }
}
