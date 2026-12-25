package org.janus.modules.authorization.port.in.access;

import java.util.List;
import java.util.UUID;

public interface IFindUsersWithPermissionUseCase {

    /**
     * @return who may do it right now by their roles, which includes users who are not active or were deleted
     */
    List<UUID> execute(String permission);
}
