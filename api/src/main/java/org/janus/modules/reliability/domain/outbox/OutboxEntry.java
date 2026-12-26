package org.janus.modules.reliability.domain.outbox;

import org.jspecify.annotations.Nullable;

import java.time.OffsetDateTime;

/**
 * An event, and what became of it.
 *
 * @param event     without what it says once a message with a secret does not wait anymore
 * @param settledAt when it was sent or refused
 */
public record OutboxEntry(OutboxEvent event, OutboxStatus status, @Nullable OffsetDateTime settledAt) {
}
