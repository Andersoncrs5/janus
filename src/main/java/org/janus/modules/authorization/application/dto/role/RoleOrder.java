package org.janus.modules.authorization.application.dto.role;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.janus.shared.domain.page.SortField;

@Getter
@RequiredArgsConstructor
public enum RoleOrder implements SortField {

    ID("id", "ASC"),
    NAME("name", "ASC"),
    SLUG("slug", "ASC"),
    IS_ACTIVE("is_active", "ASC"),
    CREATED_AT("created_at", "DESC"),
    UPDATED_AT("updated_at", "DESC");

    private final String column;
    private final String direction;
}
