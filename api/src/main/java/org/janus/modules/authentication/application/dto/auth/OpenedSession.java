package org.janus.modules.authentication.application.dto.auth;

import jakarta.annotation.Nullable;
import org.janus.modules.authentication.domain.entity.SessionEntity;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.shared.domain.security.Caller;

/**
 * What a login gives. How the client keeps it is another matter: an application gets tokens, and a browser gets a
 * cookie.
 *
 * @param deviceToken tells the device apart from others at the next logins, {@code null} when the client has it already
 */
public record OpenedSession(SessionEntity session, UserEntity user, @Nullable String deviceToken) {

    public OpenedSession(SessionEntity session, UserEntity user) {
        this(session, user, null);
    }

    /**
     * @return who does what happens in this session, but not what they may do
     */
    public Caller toCaller() {
        return Caller.builder()
                .type(Caller.Type.SESSION)
                .credentialId(session.getId())
                .userId(user.getId())
                .withTwoFactors(session.getAuthentication().isMultiFactor())
                .loggedInAt(session.getAuthentication().at())
                .build();
    }
}
