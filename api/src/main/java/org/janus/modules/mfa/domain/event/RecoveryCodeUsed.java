package org.janus.modules.mfa.domain.event;

import org.janus.modules.identity.domain.event.UserEvent;

import java.util.UUID;

/**
 * Somebody took the place of the authenticator app with a recovery code: the user, or who found the codes.
 */
public record RecoveryCodeUsed(UUID userId) implements UserEvent {

    @Override
    public String type() {
        return "user.recovery-code-used";
    }
}
