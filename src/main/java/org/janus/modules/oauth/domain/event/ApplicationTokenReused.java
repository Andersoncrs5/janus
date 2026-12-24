package org.janus.modules.oauth.domain.event;

import org.janus.modules.identity.domain.event.UserEvent;

import java.util.UUID;

/**
 * Somebody showed again a code or a refresh token that an application had used, so somebody else has it too. The tokens
 * that came from the same login stopped working.
 *
 * @param clientId of the application, as other systems know it
 * @param grantId  what ended
 */
public record ApplicationTokenReused(UUID userId, String clientId, UUID grantId) implements UserEvent {

    @Override
    public String type() {
        return "user.application-token-reused";
    }
}
