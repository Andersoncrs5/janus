package org.janus.modules.oauth.application.dto.logout;

import jakarta.annotation.Nullable;
import lombok.Builder;

/**
 * What an application sends with a user who logs out of it (OpenID Connect RP-Initiated Logout 1.0, section 2).
 *
 * @param idTokenHint shows which login the application got
 * @param redirectUri where the application wants the browser after the logout
 * @param repeated    a parameter that came more than once
 */
@Builder
public record LogoutRequest(
        @Nullable String idTokenHint,
        @Nullable String clientId,
        @Nullable String redirectUri,
        @Nullable String state,
        @Nullable String repeated
) {
}
