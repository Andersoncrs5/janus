package org.janus.modules.authorization.application.dto.userrole;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.janus.shared.domain.page.SortField;

@Getter
@RequiredArgsConstructor
public enum UserRoleOrder implements SortField {

    ID("id", "ASC"),
    USER_ID("user_id", "ASC"),
    ROLE_ID("role_id", "ASC"),
    EXPIRES_AT("expires_at", "DESC"),
    VERSION("version", "ASC"),
    CREATED_AT("created_at", "DESC"),
    UPDATED_AT("updated_at", "DESC");

    private final String column;
    private final String direction;
}
