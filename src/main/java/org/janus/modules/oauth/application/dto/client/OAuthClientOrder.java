package org.janus.modules.oauth.application.dto.client;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.janus.shared.domain.page.SortField;

@Getter
@RequiredArgsConstructor
public enum OAuthClientOrder implements SortField {
    ID("id", "ASC"),
    CLIENT_ID("client_id", "ASC"),
    NAME("name", "ASC"),
    CREATED_AT("created_at", "DESC"),
    UPDATED_AT("updated_at", "DESC"),
    DELETED_AT("deleted_at", "DESC");

    private final String column;
    private final String direction;
}
