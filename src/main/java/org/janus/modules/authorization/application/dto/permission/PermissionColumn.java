package org.janus.modules.authorization.application.dto.permission;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.janus.shared.domain.page.SortColumn;

/**
 * What the permissions can be sorted by.
 */
@Getter
@RequiredArgsConstructor
public enum PermissionColumn implements SortColumn {

    ID("id"),
    NAME("name"),
    SLUG("slug"),
    MODULE("module"),
    RESOURCE("resource"),
    ACTION("action"),
    RISK_LEVEL("riskLevel"),
    IS_ACTIVE("isActive"),
    IS_SYSTEM("isSystem"),
    VERSION("version"),
    CREATED_AT("createdAt"),
    UPDATED_AT("updatedAt"),
    DELETED_AT("deletedAt");

    private final String value;
}
