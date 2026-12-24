package org.janus.modules.mfa.domain.event;

import org.janus.modules.identity.domain.event.UserEvent;

import java.util.UUID;

/**
 * From now on the user needs more than the password to log in.
 */
public record SecondFactorEnabled(UUID userId) implements UserEvent {

    @Override
    public String type() {
        return "user.mfa-enabled";
    }
}
