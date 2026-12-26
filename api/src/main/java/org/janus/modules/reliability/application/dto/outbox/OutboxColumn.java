package org.janus.modules.reliability.application.dto.outbox;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.janus.shared.domain.page.SortColumn;

/**
 * What the events for other systems can be sorted by.
 */
@Getter
@RequiredArgsConstructor
public enum OutboxColumn implements SortColumn {

    ID("id"),
    TOPIC("topic"),
    TYPE("type"),
    SUBJECT("subject"),
    STATUS("status"),
    OCCURRED_AT("occurredAt"),
    SETTLED_AT("settledAt");

    private final String value;
}
