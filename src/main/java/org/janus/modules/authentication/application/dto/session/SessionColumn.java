package org.janus.modules.authentication.application.dto.session;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.janus.shared.domain.page.SortColumn;

/**
 * What the sessions can be sorted by.
 */
@Getter
@RequiredArgsConstructor
public enum SessionColumn implements SortColumn {

    ID("id"),
    USER_ID("userId"),
    DEVICE_ID("deviceId"),
    IP_ADDRESS("ipAddress"),
    USER_AGENT("userAgent"),
    IS_REVOKED("isRevoked"),
    EXPIRES_AT("expiresAt"),
    LAST_USED_AT("lastUsedAt"),
    VERSION("version"),
    CREATED_AT("createdAt"),
    UPDATED_AT("updatedAt"),
    DELETED_AT("deletedAt");

    private final String value;
}
