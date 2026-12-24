package org.janus.modules.authentication.port.in.token;

import org.janus.modules.authentication.application.dto.session.SessionAccess;
import org.janus.modules.authentication.domain.session.Authentication;

import java.util.UUID;

public interface IResolveSessionAccessUseCase {

    /**
     * @param authentication how the user logged in
     * @return what the user may do now after a login like this
     */
    SessionAccess execute(UUID userId, Authentication authentication);
}
