package org.janus.modules.device.application.dto;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.janus.shared.domain.page.SortColumn;

/**
 * What the devices can be sorted by.
 */
@Getter
@RequiredArgsConstructor
public enum DeviceColumn implements SortColumn {
    ID("id"),
    USER_ID("userId"),
    NAME("name"),
    PLATFORM("platform"),
    IP_ADDRESS("ipAddress"),
    USER_AGENT("userAgent"),
    LAST_SEEN_AT("lastSeenAt"),
    TRUSTED_UNTIL("trustedUntil"),
    REVOKED_AT("revokedAt"),
    SUSPICIOUS_AT("suspiciousAt"),
    VERSION("version"),
    CREATED_AT("createdAt"),
    UPDATED_AT("updatedAt"),
    DELETED_AT("deletedAt");

    private final String value;
}
