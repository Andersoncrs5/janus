package org.janus.modules.reliability.application.service.outbox;

import jakarta.annotation.Nullable;
import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.reliability.domain.outbox.OutboxEvent;
import org.janus.modules.reliability.port.out.OutboxRepository;
import org.janus.shared.domain.event.StateSource;
import org.janus.shared.infrastructure.json.JsonCodec;
import org.janus.shared.infrastructure.persistence.tx.ResultTransaction;

import java.time.Clock;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

/**
 * Writes down how everything of a kind is now, as events for other systems.
 */
@ApplicationScoped
@RequiredArgsConstructor
public class SnapshotWriter {

    private static final int BATCH = 500;

    /**
     * Something may change while the snapshot is written, and its event may come before. Who keeps the time of the last
     * event must not take the older state of the snapshot for a new one, so the snapshot is a bit older than it could be.
     */
    private static final Duration MARGIN = Duration.ofMinutes(1);

    private final OutboxRepository repository;
    private final JsonCodec json;
    private final Clock clock;

    /**
     * @param written how many events
     * @param last    where to go on, {@code null} when there is nothing left
     */
    public record Part(int written, @Nullable UUID last) {
    }

    private record Snapshot(Author actor, Object state) {
    }

    /**
     * @param after where the last part ended, {@code null} for the first one
     */
    @ResultTransaction
    public Part write(StateSource source, String topic, @Nullable UUID after) {
        OffsetDateTime time = OffsetDateTime.now(clock).minus(MARGIN);
        List<UUID> ids = source.ids().after(after, BATCH);
        int written = 0;
        for (UUID id : ids) {
            Object state = source.find(id.toString()).orElse(null);
            if (state != null) {
                repository.insert(new OutboxEvent(UUID.randomUUID(), topic, source.kind() + ".snapshot", id.toString(),
                        json.write(new Snapshot(Author.JANUS, state)), time, null));
                written++;
            }
        }
        return new Part(written, ids.isEmpty() ? null : ids.getLast());
    }
}
