package org.janus.modules.apikey.application.dto.key;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.janus.shared.domain.page.SortColumn;

/**
 * What the API keys can be sorted by.
 */
@Getter
@RequiredArgsConstructor
public enum ApiKeyColumn implements SortColumn {

    ID("id"),
    USER_ID("userId"),
    NAME("name"),
    EXPIRES_AT("expiresAt"),
    LAST_USED_AT("lastUsedAt"),
    VERSION("version"),
    CREATED_AT("createdAt"),
    UPDATED_AT("updatedAt"),
    DELETED_AT("deletedAt");

    private final String value;
}
