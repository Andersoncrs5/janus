package org.janus.modules.authentication.application.dto.session;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * @param code of the second factor, only for who has one
 */
public record StepUpDTO(
        @NotBlank
        @Size(max = 128)
        String password,

        @Size(max = 40)
        String code
) {
}
