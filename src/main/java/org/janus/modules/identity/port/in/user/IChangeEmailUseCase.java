package org.janus.modules.identity.port.in.user;

import org.janus.shared.domain.result.Result;

import java.util.UUID;

public interface IChangeEmailUseCase {

    /**
     * Sends a link to the new address, which the account gets once somebody uses the link.
     */
    Result<Void> execute(UUID userId, String email);
}
