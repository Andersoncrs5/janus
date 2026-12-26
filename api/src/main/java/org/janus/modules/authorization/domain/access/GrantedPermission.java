package org.janus.modules.authorization.domain.access;

import com.fasterxml.jackson.annotation.JsonRawValue;
import jakarta.annotation.Nullable;
import org.janus.shared.domain.enums.permission.PermissionEffectEnum;

import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * What a role says about a permission, whether the permission is turned on or not.
 *
 * @param conditions when it applies, as JSON; {@code null} means always
 * @param expiresAt  {@code null} when it is for good
 */
public record GrantedPermission(
        UUID id,
        String slug,
        PermissionEffectEnum effect,
        @JsonRawValue @Nullable String conditions,
        @Nullable OffsetDateTime expiresAt
) {
}
