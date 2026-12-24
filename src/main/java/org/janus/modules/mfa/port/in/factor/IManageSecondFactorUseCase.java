package org.janus.modules.mfa.port.in.factor;

import org.janus.modules.mfa.application.dto.factor.EnrollDTO;
import org.janus.modules.mfa.application.dto.factor.EnrollmentDTO;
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
     */
    Result<Void> confirm(UUID userId, String code);

    /**
     * Forgets the app.
     */
    Result<Void> disable(UUID userId);
}
