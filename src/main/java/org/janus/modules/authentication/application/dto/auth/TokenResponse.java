package org.janus.modules.authentication.application.dto.auth;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.With;
import org.janus.modules.identity.application.dto.user.UserDTO;
import org.jspecify.annotations.Nullable;

import java.time.OffsetDateTime;
import java.util.List;

/**
 * @param deviceToken for the header {@code X-Device-Token} of the next logins. It is only here when the device has none
 *                    yet
 */
@With
public record TokenResponse(
        String token,

        OffsetDateTime expToken,

        String refreshToken,

        OffsetDateTime expRefreshToken,

        UserDTO user,

        List<String> roles,
        @JsonInclude(JsonInclude.Include.NON_NULL)
        @Nullable String deviceToken
) {
}
