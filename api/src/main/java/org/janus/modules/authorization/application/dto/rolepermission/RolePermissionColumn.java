package org.janus.modules.authorization.application.dto.rolepermission;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.janus.shared.domain.page.SortColumn;

/**
 * What the permissions of the roles can be sorted by.
 */
@Getter
@RequiredArgsConstructor
public enum RolePermissionColumn implements SortColumn {

    ID("id"),
    ROLE_ID("roleId"),
    PERMISSION_ID("permissionId"),
    EFFECT("effect"),
    EXPIRES_AT("expiresAt"),
    ASSIGNED_AT("assignedAt"),
    VERSION("version"),
    CREATED_AT("createdAt"),
    UPDATED_AT("updatedAt"),
    DELETED_AT("deletedAt");

    private final String value;
}
