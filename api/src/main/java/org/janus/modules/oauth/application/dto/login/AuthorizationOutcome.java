package org.janus.modules.oauth.application.dto.login;

import jakarta.annotation.Nullable;
import org.janus.modules.authorization.domain.entity.PermissionEntity;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.modules.oauth.domain.entity.OAuthClientEntity;
import org.janus.modules.oauth.domain.login.ResponseMode;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * What happens to a user whom an application sent to log in.
 */
public sealed interface AuthorizationOutcome {

    /**
     * Nobody knows whether the application is who it says, so the browser stays here.
     */
    record Stopped(String problem) implements AuthorizationOutcome {
    }

    /**
     * The browser goes back to the application, with a code or with what went wrong.
     */
    record Answered(ResponseMode mode, String redirectUri, Map<String, String> parameters)
            implements AuthorizationOutcome {
    }

    /**
     * The user has to do something first, and then the browser comes back with the same request.
     *
     * @param mark goes with the request when a login from before does not count
     */
    record UserNeeded(Step step, @Nullable String mark) implements AuthorizationOutcome {
    }

    enum Step {
        LOG_IN,
        /**
         * Log in as the user that the application means, who is not the one of the browser.
         */
        SWITCH_USER,
        /**
         * Prove again that they are who is logged in.
         */
        CONFIRM_LOGIN,
        /**
         * The same, but the password is not enough.
         */
        USE_TWO_FACTORS,
        CHOOSE_ACCOUNT,
        REGISTER
    }

    /**
     * The user has to say whether the application may have what it asks for.
     *
     * @param redirectUri where the browser goes after that
     * @param scopes      what the user can give
     * @param permissions the ones among the scopes
     */
    record ConsentNeeded(
            OAuthClientEntity client,
            UserEntity user,
            String redirectUri,
            Set<String> scopes,
            List<PermissionEntity> permissions
    ) implements AuthorizationOutcome {
    }
}
