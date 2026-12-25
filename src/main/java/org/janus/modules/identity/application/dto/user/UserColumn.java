package org.janus.modules.identity.application.dto.user;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.janus.shared.domain.page.SortColumn;

/**
 * What the users can be sorted by.
 */
@Getter
@RequiredArgsConstructor
public enum UserColumn implements SortColumn {

    ID("id"),
    EMAIL("email"),
    USERNAME("username"),
    FULL_NAME("fullName"),
    IS_ACTIVE("isActive"),
    IS_EMAIL_VERIFIED("isEmailVerified"),
    LAST_LOGIN_AT("lastLoginAt"),
    VERSION("version"),
    CREATED_AT("createdAt"),
    UPDATED_AT("updatedAt"),
    DELETED_AT("deletedAt");

    private final String value;
}
