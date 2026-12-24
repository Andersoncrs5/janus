package org.janus.modules.identity.port.in.user;

import java.time.OffsetDateTime;
import java.util.UUID;

public interface IRecordLoginUseCase {

    /**
     * Keeps when the user logged in for the last time.
     */
    void execute(UUID userId, OffsetDateTime at);
}
