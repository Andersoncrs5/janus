package org.janus.modules.reliability.application.dto.inbox;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.janus.shared.domain.page.SortColumn;

/**
 * What the messages of the applications can be sorted by.
 */
@Getter
@RequiredArgsConstructor
public enum InboxColumn implements SortColumn {

    ID("id"),
    SENDER_ID("senderId"),
    MESSAGE_ID("messageId"),
    TYPE("type"),
    SOURCE("source"),
    STATUS("status"),
    RECEIVED_AT("receivedAt"),
    WAITS("waits"),
    NEXT_ATTEMPT_AT("nextAttemptAt");

    private final String value;
}
