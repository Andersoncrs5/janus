package org.janus.modules.reliability.application.dto.deadletter;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.janus.shared.domain.page.SortColumn;

/**
 * What the dead letters can be sorted by.
 */
@Getter
@RequiredArgsConstructor
public enum DeadLetterColumn implements SortColumn {

    ID("id"),
    QUEUE("queue"),
    TYPE("type"),
    SUBJECT("subject"),
    CREATED_AT("createdAt"),
    DIED_AT("diedAt");

    private final String value;
}
