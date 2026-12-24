package org.janus.modules.identity.domain.event;

import java.util.UUID;

/**
 * A user may not use the system anymore, because the account was deactivated or deleted.
 */
public record UserDeactivated(UUID userId) {
}
