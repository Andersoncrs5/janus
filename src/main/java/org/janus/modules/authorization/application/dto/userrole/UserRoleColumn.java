package org.janus.modules.authorization.application.dto.userrole;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.janus.shared.domain.page.SortColumn;

/**
 * What the roles of the users can be sorted by.
 */
@Getter
@RequiredArgsConstructor
public enum UserRoleColumn implements SortColumn {

    ID("id"),
    USER_ID("userId"),
    ROLE_ID("roleId"),
    EXPIRES_AT("expiresAt"),
    VERSION("version"),
    CREATED_AT("createdAt"),
    UPDATED_AT("updatedAt"),
    DELETED_AT("deletedAt");

    private final String value;
}
