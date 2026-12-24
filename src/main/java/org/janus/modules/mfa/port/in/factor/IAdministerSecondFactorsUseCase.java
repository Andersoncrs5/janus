package org.janus.modules.mfa.port.in.factor;

import org.janus.shared.domain.result.Result;
import org.janus.shared.domain.security.Caller;

import java.util.UUID;

/**
 * What an operator does with the second factor of other users.
 */
public interface IAdministerSecondFactorsUseCase {

    /**
     * Removes the second factor of a user who lost it. From then on the password is enough to log in.
     */
    Result<Void> reset(UUID userId, Caller operator);
}
