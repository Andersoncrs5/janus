package org.janus.modules.authorization.application.dto.userrole;

import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.NotNull;

import java.time.OffsetDateTime;
import java.util.UUID;

public record CreateUserRoleDTO(
        @NotNull
        UUID userId,

        @NotNull
        UUID roleId,

        @Future
        OffsetDateTime expiresAt
) {
}
