package org.janus.modules.authorization.application.dto.permission;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.janus.shared.domain.page.SortField;

@Getter
@RequiredArgsConstructor
public enum PermissionOrder implements SortField {

    ID("id", "ASC"),
    NAME("name", "ASC"),
    SLUG("slug", "ASC"),
    MODULE("module", "ASC"),
    RESOURCE("resource", "ASC"),
    RISK_LEVEL("risk_level", "ASC"),
    CREATED_AT("created_at", "DESC"),
    UPDATED_AT("updated_at", "DESC");

    private final String column;
    private final String direction;
}
