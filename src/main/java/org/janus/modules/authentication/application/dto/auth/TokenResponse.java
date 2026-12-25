package org.janus.modules.authentication.application.dto.auth;

import org.janus.modules.identity.application.dto.user.UserDTO;

import java.time.OffsetDateTime;
import java.util.List;

public record TokenResponse(
        String token,

        OffsetDateTime expToken,

        String refreshToken,

        OffsetDateTime expRefreshToken,

        UserDTO user,

        List<String> roles
) {
}
