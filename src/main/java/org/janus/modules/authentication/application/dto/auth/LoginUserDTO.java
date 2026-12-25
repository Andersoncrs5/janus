package org.janus.modules.authentication.application.dto.auth;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
public record LoginUserDTO(
        @NotBlank
        @Size(max = 320)
        String email,

        @NotBlank
        @Size(max = 128)
        String password
) {
}
