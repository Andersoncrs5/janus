package org.janus.modules.authentication.application.dto.session;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.janus.shared.domain.page.SortField;

@Getter
@RequiredArgsConstructor
public enum SessionOrder implements SortField {

    ID("id", "ASC"),
    USER_ID("user_id", "ASC"),
    IP_ADDRESS("ip_address", "ASC"),
    USER_AGENT("user_agent", "ASC"),
    IS_REVOKED("is_revoked", "ASC"),
    EXPIRES_AT("expires_at", "DESC"),
    LAST_USED_AT("last_used_at", "DESC"),
    VERSION("version", "ASC"),
    CREATED_AT("created_at", "DESC"),
    UPDATED_AT("updated_at", "DESC"),
    DELETED_AT("deleted_at", "DESC");

    private final String column;
    private final String direction;
}
