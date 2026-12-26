package org.janus.modules.oauth.port.in.login;

import jakarta.annotation.Nullable;
import org.janus.modules.authentication.application.dto.auth.OpenedSession;
import org.janus.modules.oauth.application.dto.login.AuthorizationOutcome;
import org.janus.modules.oauth.application.dto.login.AuthorizationRequest;
import org.janus.modules.oauth.application.dto.login.ShownConsent;

/**
 * Lets the users of Janus into the applications (RFC 6749, section 4.1, and OpenID Connect).
 */
public interface IAuthorizeUseCase {

    /**
     * @param opened the session of the browser, if there is one
     * @return a code for the application, or what the user has to do before that
     */
    AuthorizationOutcome execute(AuthorizationRequest request, @Nullable OpenedSession opened);

    /**
     * Records what the user lets the application have, and goes on.
     */
    AuthorizationOutcome allow(AuthorizationRequest request, OpenedSession opened, ShownConsent consent);

    /**
     * Tells the application that the user said no.
     */
    AuthorizationOutcome deny(AuthorizationRequest request);
}
