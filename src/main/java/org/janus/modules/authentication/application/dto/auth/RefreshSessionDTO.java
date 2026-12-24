package org.janus.modules.authentication.application.dto.auth;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RefreshSessionDTO(
        @NotBlank
        @Size(max = 128)
        String refreshToken
) {
}
