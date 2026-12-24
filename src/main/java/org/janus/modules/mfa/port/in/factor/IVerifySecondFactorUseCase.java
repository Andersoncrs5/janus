package org.janus.modules.mfa.port.in.factor;

import org.janus.shared.domain.result.Result;

import java.util.UUID;

public interface IVerifySecondFactorUseCase {

    /**
     * @return whether the user has to give a code besides the password
     */
    boolean isEnabled(UUID userId);

    /**
     * Checks a code of the authenticator app of the user, or one of their recovery codes.
     */
    Result<Void> execute(UUID userId, String code);
}
