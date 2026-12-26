package org.janus.modules.authorization.application.dto.rolepermission;

import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.janus.shared.domain.enums.permission.PermissionEffectEnum;
import org.janus.shared.domain.validations.JsonObjectText;
import org.janus.shared.domain.validations.WithinYears;

import java.time.OffsetDateTime;
import java.util.UUID;

public record CreateRolePermissionDTO(
        @NotNull(message = "Role ID is required")
        UUID roleId,

        @NotNull(message = "Permission ID is required")
        UUID permissionId,

        PermissionEffectEnum effect,

        @Size(max = 10_000)
        @JsonObjectText
        String conditions,

        @Future
        @WithinYears(100)
        OffsetDateTime expiresAt
) {
}
