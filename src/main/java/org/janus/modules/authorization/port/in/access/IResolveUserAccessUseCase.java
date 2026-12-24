package org.janus.modules.authorization.port.in.access;

import org.janus.modules.authorization.domain.access.UserAccess;

import java.util.UUID;

public interface IResolveUserAccessUseCase {

    UserAccess execute(UUID userId);
}
