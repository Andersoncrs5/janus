package org.janus.modules.audit.domain.record;

import jakarta.annotation.Nullable;
import lombok.Builder;
import org.janus.shared.domain.client.Actor;
import org.janus.shared.domain.client.ClientInfo;

import java.time.OffsetDateTime;

/**
 * Something that happened, or that somebody wanted and did not get.
 *
 * @param id      {@code null} until it is stored
 * @param subject who or what it is about, such as the id of a user
 * @param client  where the request came from, {@code null} when there was none
 * @param traceId finds it in the logs and in the traces
 * @param data    the event as a JSON object, which only has ids
 */
@Builder
public record AuditRecord(
        @Nullable Long id,
        OffsetDateTime occurredAt,
        String event,
        Outcome outcome,
        Actor actor,
        @Nullable String subject,
        @Nullable ClientInfo client,
        @Nullable String traceId,
        String data
) {
}
