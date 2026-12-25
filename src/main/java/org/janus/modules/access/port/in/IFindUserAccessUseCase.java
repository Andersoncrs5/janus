package org.janus.modules.access.port.in;

import org.janus.modules.access.application.dto.UserAccessDTO;
import org.janus.shared.domain.result.Result;

import java.util.UUID;

public interface IFindUserAccessUseCase {

    /**
     * Tells what a user may do right now, whether they are there or not.
     */
    Result<UserAccessDTO> execute(UUID userId);
}
