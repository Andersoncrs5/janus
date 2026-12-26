package org.janus.modules.identity.domain.event;

import java.util.UUID;

/**
 * The user has another password, and who knew the old one must not stay in.
 */
public record PasswordChanged(UUID userId) implements UserEvent {

    @Override
    public String type() {
        return "user.password-changed";
    }
}
