package org.janus.modules.identity.port.in.credential;

import org.janus.shared.domain.result.Result;

import java.util.UUID;

public interface ISetPasswordUseCase {

    /**
     * Gives the user a password, in the place of the one that they may have.
     */
    Result<Void> execute(UUID userId, String password);
}
