package org.janus.modules.authorization.port.in.access;

import org.janus.modules.authorization.domain.access.UserAccess;

import java.util.UUID;

public interface IResolveUserAccessUseCase {

    UserAccess execute(UUID userId);

    /**
     * @return what the user has whatever another system decides about its groups
     */
    UserAccess withoutProvisionedGroups(UUID userId);
}
