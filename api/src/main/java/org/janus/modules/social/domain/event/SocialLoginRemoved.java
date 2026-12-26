package org.janus.modules.social.domain.event;

import org.janus.modules.identity.domain.event.UserEvent;

import java.util.UUID;

/**
 * The user cannot log in with an account at a provider anymore.
 */
public record SocialLoginRemoved(UUID userId, UUID socialLoginId, String provider) implements UserEvent {

    @Override
    public String type() {
        return "user.social-login-removed";
    }
}
