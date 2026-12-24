package org.janus.modules.authentication.application.dto.auth;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * @param code from the authenticator app, or a recovery code
 */
public record CompleteLoginDTO(
        @NotBlank
        @Size(max = 128)
        String mfaToken,

        @NotBlank
        @Size(max = 40)
        String code
) {
}
