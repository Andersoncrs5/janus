package org.janus.modules.identity.domain.event;

import java.util.UUID;

/**
 * The user proved that they read the mailbox.
 */
public record EmailVerified(UUID userId) implements UserEvent {

    @Override
    public String type() {
        return "user.email-verified";
    }
}
