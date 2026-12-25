package org.janus.modules.authorization.application.dto.role;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.janus.shared.domain.page.SortColumn;

/**
 * What the roles can be sorted by.
 */
@Getter
@RequiredArgsConstructor
public enum RoleColumn implements SortColumn {

    ID("id"),
    NAME("name"),
    SLUG("slug"),
    IS_ACTIVE("isActive"),
    IS_SYSTEM("isSystem"),
    VERSION("version"),
    CREATED_AT("createdAt"),
    UPDATED_AT("updatedAt"),
    DELETED_AT("deletedAt");

    private final String value;
}
