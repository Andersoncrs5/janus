package org.janus.modules.mfa.domain.event;

import org.janus.modules.identity.domain.event.UserEvent;

import java.util.UUID;

public record SecondFactorDisabled(UUID userId) implements UserEvent {

    @Override
    public String type() {
        return "user.mfa-disabled";
    }
}
