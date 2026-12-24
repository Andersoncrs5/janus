package org.janus.modules.mfa.port.in.factor;

import org.janus.modules.mfa.application.dto.factor.EnrollDTO;
import org.janus.modules.mfa.application.dto.factor.EnrollmentDTO;
import org.janus.modules.mfa.application.dto.factor.RecoveryCodesDTO;
import org.janus.modules.mfa.application.dto.factor.SecondFactorDTO;
import org.janus.shared.domain.result.Result;

import java.util.UUID;

/**
 * What users do with their own second factor.
 */
public interface IManageSecondFactorUseCase {

    SecondFactorDTO find(UUID userId);

    /**
     * Creates the secret of an authenticator app, which does not count until the user confirms it.
     */
    Result<EnrollmentDTO> enroll(UUID userId, EnrollDTO dto);

    /**
     * Enables the app that was added, after a code proves that it has the secret.
     *
     * @return what lets the user in without the app
     */
    Result<RecoveryCodesDTO> confirm(UUID userId, String code);

    /**
     * Gives new recovery codes, and the old ones do not work anymore.
     */
    Result<RecoveryCodesDTO> renewRecoveryCodes(UUID userId);

    /**
     * Forgets the app and the recovery codes.
     */
    Result<Void> disable(UUID userId);
}
