package org.janus.modules.authentication.application.dto.auth;

import jakarta.validation.constraints.NotBlank;
import org.janus.modules.identity.application.dto.user.UserDTO;

import java.time.OffsetDateTime;
import java.util.List;

public record TokenResponse(
        @NotBlank
        String token,

        OffsetDateTime expToken,

        @NotBlank
        String refreshToken,

        OffsetDateTime expRefreshToken,

        UserDTO user,

        List<String> roles
) {
}