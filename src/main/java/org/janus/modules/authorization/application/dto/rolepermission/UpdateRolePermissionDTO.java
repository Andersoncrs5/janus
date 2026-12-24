package org.janus.modules.authorization.application.dto.rolepermission;

import jakarta.validation.constraints.Future;

import org.janus.shared.domain.enums.permission.PermissionEffectEnum;

import java.time.OffsetDateTime;

public record UpdateRolePermissionDTO(
        PermissionEffectEnum effect,
        String conditions,
        @Future
        OffsetDateTime expiresAt
) {
}