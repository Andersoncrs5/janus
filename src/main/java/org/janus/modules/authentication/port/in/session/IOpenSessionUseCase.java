package org.janus.modules.authentication.port.in.session;

import org.janus.modules.authentication.application.dto.auth.OpenedSession;
import org.janus.modules.authentication.domain.session.AuthenticationMethod;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.shared.domain.client.ClientInfo;
import org.janus.shared.domain.result.Result;

import java.util.Set;

public interface IOpenSessionUseCase {

    /**
     * Opens a session for a user who has just proved who they are.
     *
     * @param methods how the user proved it
     */
    Result<OpenedSession> execute(UserEntity user, ClientInfo client, Set<AuthenticationMethod> methods);
}
