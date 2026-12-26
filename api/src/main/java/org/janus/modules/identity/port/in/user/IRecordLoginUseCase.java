package org.janus.modules.identity.port.in.user;

import java.time.OffsetDateTime;
import java.util.UUID;

public interface IRecordLoginUseCase {

    /**
     * Keeps when the user logged in for the last time. Until the transaction ends nobody can deactivate or delete
     * the user, so what a login creates in it is there to be ended.
     *
     * @return false when the user is not active, or not there, and must not log in
     */
    boolean execute(UUID userId, OffsetDateTime at);
}
