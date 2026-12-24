package org.janus.modules.authentication.application.service.token;

import org.janus.modules.authorization.domain.access.UserAccess;

/**
 * What may be done in a session.
 *
 * @param access              nothing while the second factor is missing
 * @param secondFactorMissing whether a role of the user needs a second factor that they did not give
 */
public record SessionAccess(UserAccess access, boolean secondFactorMissing) {
}
