package org.janus.modules.reliability.application.dto.inbox;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.janus.shared.domain.page.SortField;

@Getter
@RequiredArgsConstructor
public enum InboxOrder implements SortField {

    ID("id", "ASC"),
    MESSAGE_KEY("message_key", "ASC"),
    CONSUMER_GROUP("consumer_group", "ASC"),
    STATUS("status", "ASC"),
    CREATED_AT("created_at", "DESC"),
    UPDATED_AT("updated_at", "DESC");

    private final String column;
    private final String direction;
}
