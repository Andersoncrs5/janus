package org.janus.modules.oauth.domain.logout;

import jakarta.annotation.Nullable;
import org.janus.modules.oauth.domain.login.UserGrant;

import java.util.UUID;

/**
 * A user who is logged in to an application.
 *
 * @param sessionId of the user in Janus, while Janus remembers it
 */
public record ApplicationLogin(UUID clientId, UUID userId, @Nullable UUID sessionId) {

    public static ApplicationLogin of(UserGrant grant) {
        return new ApplicationLogin(grant.clientId(), grant.userId(), grant.sessionId());
    }
}
