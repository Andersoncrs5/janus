package org.janus.modules.authorization.application.dto.rolepermission;


import org.janus.shared.domain.enums.permission.PermissionEffectEnum;

import java.time.OffsetDateTime;

public record UpdateRolePermissionDTO(
        PermissionEffectEnum effect,
        String conditions,
        OffsetDateTime expiresAt
) {
}