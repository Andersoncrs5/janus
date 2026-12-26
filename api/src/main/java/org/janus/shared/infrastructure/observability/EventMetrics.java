package org.janus.shared.infrastructure.observability;

import io.micrometer.core.instrument.MeterRegistry;
import io.quarkus.runtime.StartupEvent;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;
import jakarta.enterprise.event.TransactionPhase;
import lombok.RequiredArgsConstructor;
import org.janus.shared.domain.event.DomainEvent;
import org.janus.shared.domain.event.Refusal;

import java.util.List;
import java.util.Objects;

/**
 * Counts everything that happens and everything that is refused, so that somebody notices when there is more of it than
 * usual.
 */
@ApplicationScoped
@RequiredArgsConstructor
public class EventMetrics {

    /**
     * What seldom happens, and what the alerts look for. Prometheus sees what goes up, but not what begins with one.
     */
    private static final List<String> RARE = List.of("session.refresh-token-reused", "user.application-token-reused",
            "session.impersonated", "session.unusual", "device.suspected");

    private final MeterRegistry meters;

    void begin(@Observes StartupEvent start) {
        RARE.forEach(type -> meters.counter("janus.events", "type", type));
    }

    /**
     * What a transaction undoes did not happen.
     */
    void count(@Observes(during = TransactionPhase.AFTER_SUCCESS) DomainEvent event) {
        meters.counter("janus.events", "type", event.type()).increment();
    }

    void count(@Observes Refusal refusal) {
        String reason = Objects.requireNonNullElse(refusal.reason(), "unknown");
        meters.counter("janus.refusals", "type", refusal.type(), "reason", reason).increment();
    }
}
