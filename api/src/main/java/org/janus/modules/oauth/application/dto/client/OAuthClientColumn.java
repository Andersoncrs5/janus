package org.janus.modules.oauth.application.dto.client;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.janus.shared.domain.page.SortColumn;

/**
 * What the applications can be sorted by.
 */
@Getter
@RequiredArgsConstructor
public enum OAuthClientColumn implements SortColumn {

    ID("id"),
    CLIENT_ID("clientId"),
    NAME("name"),
    TYPE("type"),
    IS_ACTIVE("isActive"),
    IS_TRUSTED("isTrusted"),
    VERSION("version"),
    CREATED_AT("createdAt"),
    UPDATED_AT("updatedAt"),
    DELETED_AT("deletedAt");

    private final String value;
}
