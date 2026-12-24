package org.janus.modules.mfa.domain.event;

import org.janus.modules.identity.domain.event.UserEvent;

import java.util.UUID;

/**
 * The recovery codes that the user had do not work anymore.
 */
public record RecoveryCodesRenewed(UUID userId) implements UserEvent {

    @Override
    public String type() {
        return "user.recovery-codes-renewed";
    }
}
