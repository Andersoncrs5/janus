package org.janus.modules.identity.port.in.personal;

import java.util.List;
import java.util.UUID;

public interface IEraseDeletedUsersUseCase {

    /**
     * @return the first users that were deleted so long ago that Janus has to forget them
     */
    List<UUID> find();

    void erase(UUID userId);
}
