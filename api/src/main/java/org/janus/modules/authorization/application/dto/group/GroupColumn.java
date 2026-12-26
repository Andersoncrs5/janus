package org.janus.modules.authorization.application.dto.group;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.janus.shared.domain.page.SortColumn;

/**
 * What the groups can be sorted by.
 */
@Getter
@RequiredArgsConstructor
public enum GroupColumn implements SortColumn {

    ID("id"),
    NAME("name"),
    IS_PROVISIONED("isProvisioned"),
    EXTERNAL_ID("externalId"),
    VERSION("version"),
    CREATED_AT("createdAt"),
    UPDATED_AT("updatedAt"),
    DELETED_AT("deletedAt");

    private final String value;
}
