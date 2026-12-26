package org.janus.modules.oauth.application.dto.token;

import org.janus.modules.oauth.domain.login.OAuthRefreshToken;

import java.util.Map;
import java.util.UUID;

/**
 * A token that Janus gave to an application, although it may have ended since.
 */
public sealed interface IssuedToken {

    /**
     * What an application changes for new tokens.
     */
    record Refresh(OAuthRefreshToken token) implements IssuedToken {
    }

    /**
     * An access token for a user.
     */
    record OfUser(UUID grantId, Map<String, Object> claims) implements IssuedToken {
    }

    /**
     * An access token of an application that acts for itself.
     */
    record OfApplication(Map<String, Object> claims) implements IssuedToken {
    }
}
