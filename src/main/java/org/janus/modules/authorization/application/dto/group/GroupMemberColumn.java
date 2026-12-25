package org.janus.modules.authorization.application.dto.group;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.janus.shared.domain.page.SortColumn;

/**
 * What the members of a group can be sorted by.
 */
@Getter
@RequiredArgsConstructor
public enum GroupMemberColumn implements SortColumn {

    USER_ID("userId"),
    CREATED_AT("createdAt");

    private final String value;
}
