package org.janus.modules.identity.application.dto.user;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ResetPasswordDTO(
        @NotBlank
        @Size(max = 128)
        String token,

        @NotBlank
        @Size(max = 128)
        String password
) {
}
