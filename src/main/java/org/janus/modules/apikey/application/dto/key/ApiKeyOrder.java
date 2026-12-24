package org.janus.modules.apikey.application.dto.key;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.janus.shared.domain.page.SortField;

@Getter
@RequiredArgsConstructor
public enum ApiKeyOrder implements SortField {

    ID("id", "ASC"),
    USER_ID("user_id", "ASC"),
    NAME("name", "ASC"),
    EXPIRES_AT("expires_at", "ASC"),
    LAST_USED_AT("last_used_at", "DESC NULLS LAST"),
    CREATED_AT("created_at", "DESC"),
    DELETED_AT("deleted_at", "DESC");

    private final String column;
    private final String direction;
}
