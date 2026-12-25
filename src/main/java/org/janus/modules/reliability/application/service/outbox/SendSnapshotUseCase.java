package org.janus.modules.reliability.application.service.outbox;

import io.quarkus.arc.All;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import org.janus.modules.reliability.port.in.outbox.ISendSnapshotUseCase;
import org.janus.modules.reliability.port.out.OutboxRepository;
import org.janus.shared.domain.event.StateSource;
import org.janus.shared.domain.result.Result;
import org.janus.shared.infrastructure.background.Pause;
import org.janus.shared.infrastructure.properties.EventProperties;

import java.time.Duration;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Not a transaction, because it may take long. Who hears the same twice only has the same state again.
 */
@ApplicationScoped
public class SendSnapshotUseCase implements ISendSnapshotUseCase {

    /**
     * New events have to wait until Kafka has these.
     */
    private static final long MOST_WAITING = 5_000;
    private static final Duration PAUSE = Duration.ofSeconds(1);
    private static final int PATIENCE = 600;

    private final List<StateSource> sources;
    private final EventProperties properties;
    private final SnapshotWriter writer;
    private final OutboxRepository repository;
    private final Pause pause;

    @Inject
    public SendSnapshotUseCase(
            @All List<StateSource> sources,
            EventProperties properties,
            SnapshotWriter writer,
            OutboxRepository repository,
            Pause pause
    ) {
        this.sources = sources.stream().sorted(Comparator.comparing(StateSource::kind)).toList();
        this.properties = properties;
        this.writer = writer;
        this.repository = repository;
        this.pause = pause;
    }

    @Override
    public Result<Map<String, Long>> execute() {
        if (!properties.enabled()) {
            return Result.conflict("Nobody hears about events, because EVENTS_ENABLED is false");
        }
        Map<String, Long> told = new LinkedHashMap<>();
        for (StateSource source : sources) {
            String topic = properties.topicOf(source.kind() + ".snapshot").orElse(null);
            if (topic == null) {
                continue;
            }
            long written = 0;
            UUID last = null;
            do {
                if (!hasRoom()) {
                    return Result.failure("Kafka does not take the events", 503);
                }
                SnapshotWriter.Part part = writer.write(source, topic, last);
                written += part.written();
                last = part.last();
            } while (last != null);
            told.put(source.kind(), written);
        }
        return Result.ok(told);
    }

    private boolean hasRoom() {
        for (int attempt = 0; attempt < PATIENCE; attempt++) {
            if (repository.count() <= MOST_WAITING) {
                return true;
            }
            pause.last(PAUSE);
        }
        return false;
    }
}
