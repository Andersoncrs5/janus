package org.janus.modules.authentication.application.dto.auth;

import org.janus.modules.authentication.domain.entity.SessionEntity;
import org.janus.modules.identity.domain.entity.UserEntity;

/**
 * What a login gives. How the client keeps it is another matter: an application gets tokens, and a browser gets a cookie.
 */
public record OpenedSession(SessionEntity session, UserEntity user) {
}
