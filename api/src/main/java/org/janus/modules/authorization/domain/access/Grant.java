package org.janus.modules.authorization.domain.access;

import org.janus.shared.domain.enums.permission.PermissionEffectEnum;

/**
 * A permission that a role allows or denies.
 *
 * @param role       slug of the role
 * @param permission slug of the permission
 * @param conditions when the grant applies, as JSON; {@code null} means always
 */
public record Grant(String role, String permission, PermissionEffectEnum effect, String conditions) {
}
