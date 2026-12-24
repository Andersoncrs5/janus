package org.janus.modules.identity.domain.event;

import java.util.UUID;

public record EmailChanged(UUID userId) implements UserEvent {

    @Override
    public String type() {
        return "user.email-changed";
    }
}
