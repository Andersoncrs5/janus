package org.janus.modules.authentication.port.in.token;

import org.janus.modules.authentication.application.dto.session.SessionAccess;
import org.janus.modules.authentication.domain.entity.SessionEntity;

public interface IResolveSessionAccessUseCase {

    /**
     * @return what the user may do now in this session
     */
    SessionAccess execute(SessionEntity session);
}
