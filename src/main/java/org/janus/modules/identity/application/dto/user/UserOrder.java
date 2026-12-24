package org.janus.modules.identity.application.dto.user;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.janus.shared.domain.page.SortField;

@Getter
@RequiredArgsConstructor
public enum UserOrder implements SortField {

    ID("id", "ASC"),
    USERNAME("username", "ASC"),
    EMAIL("email", "ASC"),
    FULL_NAME("full_name", "ASC"),
    VERSION("version", "ASC"),
    CREATED_AT("created_at", "DESC"),
    UPDATED_AT("updated_at", "DESC"),
    DELETED_AT("deleted_at", "DESC");

    private final String column;
    private final String direction;
}
