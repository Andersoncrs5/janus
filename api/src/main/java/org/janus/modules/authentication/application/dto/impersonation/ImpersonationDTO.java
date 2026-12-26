package org.janus.modules.authentication.application.dto.impersonation;

import org.eclipse.microprofile.openapi.annotations.media.Schema;
import org.janus.modules.identity.application.dto.user.UserDTO;

import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * What lets an operator act as a user. There is no refresh token, so it is over when the token is.
 */
@Schema(name = "ImpersonationDTO")
public record ImpersonationDTO(String token, OffsetDateTime expToken, UUID sessionId, UserDTO user) {
}
