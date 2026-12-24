package org.janus.modules.authentication.application.dto.auth;

import org.janus.modules.authentication.domain.entity.SessionEntity;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.shared.domain.security.Caller;

/**
 * What a login gives. How the client keeps it is another matter: an application gets tokens, and a browser gets a
 * cookie.
 */
public record OpenedSession(SessionEntity session, UserEntity user) {

    /**
     * @return who does what happens in this session, but not what they may do
     */
    public Caller toCaller() {
        return Caller.builder()
                .type(Caller.Type.SESSION)
                .credentialId(session.getId())
                .userId(user.getId())
                .loggedInAt(session.getAuthentication().at())
                .build();
    }
}
