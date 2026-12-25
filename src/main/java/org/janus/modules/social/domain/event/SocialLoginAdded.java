package org.janus.modules.social.domain.event;

import org.janus.modules.identity.domain.event.UserEvent;

import java.util.UUID;

/**
 * The user can log in with an account at a provider.
 */
public record SocialLoginAdded(UUID userId, UUID socialLoginId, String provider) implements UserEvent {

    @Override
    public String type() {
        return "user.social-login-added";
    }
}
