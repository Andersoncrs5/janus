package org.janus.modules.oauth.application.dto.logout;

import jakarta.annotation.Nullable;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.modules.oauth.domain.entity.OAuthClientEntity;

/**
 * What comes after an application asks to log a user out.
 */
public sealed interface LogoutOutcome {

    /**
     * @param goesTo the application that takes the user back, {@code null} when none does
     */
    record LoggedOut(@Nullable String goesTo) implements LogoutOutcome {
    }

    /**
     * Any site could have sent the user here, so the user says whether they want it.
     *
     * @param client  who asks for it, when it is known
     * @param problem why the user does not go back to the application, for who wrote it
     */
    record ConfirmationNeeded(
            UserEntity user,
            @Nullable OAuthClientEntity client,
            @Nullable String goesTo,
            @Nullable String problem
    ) implements LogoutOutcome {
    }
}
