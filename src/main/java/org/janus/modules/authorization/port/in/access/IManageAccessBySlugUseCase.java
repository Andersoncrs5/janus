package org.janus.modules.authorization.port.in.access;

import jakarta.annotation.Nullable;
import org.janus.shared.domain.enums.permission.PermissionEffectEnum;
import org.janus.shared.domain.result.Result;
import org.janus.shared.domain.security.Caller;

import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * Links users, roles and permissions by the names that applications know them by.
 */
public interface IManageAccessBySlugUseCase {

    /**
     * @return the user
     */
    Result<UUID> giveRole(UUID userId, String role, @Nullable OffsetDateTime expiresAt, Caller operator);

    /**
     * @return the user
     */
    Result<UUID> takeRole(UUID userId, String role, Caller operator);

    /**
     * @param effect     {@code null} means that the role allows it
     * @param conditions {@code null} means always
     * @return the role
     */
    Result<UUID> grant(String role, String permission, @Nullable PermissionEffectEnum effect,
                       @Nullable String conditions, @Nullable OffsetDateTime expiresAt, Caller operator);

    /**
     * @return the role
     */
    Result<UUID> revoke(String role, String permission, Caller operator);
}
