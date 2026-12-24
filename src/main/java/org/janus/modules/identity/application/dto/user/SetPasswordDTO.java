package org.janus.modules.identity.application.dto.user;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SetPasswordDTO(
        @NotBlank
        @Size(max = 128)
        String password
) {
}
