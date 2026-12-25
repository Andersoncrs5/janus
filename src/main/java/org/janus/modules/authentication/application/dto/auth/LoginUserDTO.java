package org.janus.modules.authentication.application.dto.auth;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.janus.shared.domain.validations.SingleLine;

public record LoginUserDTO(
        @NotBlank
        @Size(max = 320)
        @SingleLine
        String email,

        @NotBlank
        @Size(max = 128)
        String password
) {
}
