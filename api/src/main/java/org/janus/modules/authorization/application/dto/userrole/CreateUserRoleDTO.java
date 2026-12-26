package org.janus.modules.authorization.application.dto.userrole;

import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.NotNull;
import org.janus.shared.domain.validations.WithinYears;

import java.time.OffsetDateTime;
import java.util.UUID;

public record CreateUserRoleDTO(
        @NotNull
        UUID userId,

        @NotNull
        UUID roleId,

        @Future
        @WithinYears(100)
        OffsetDateTime expiresAt
) {
}
