package org.janus.modules.reliability.adapter.in.event;

import jakarta.annotation.Priority;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;
import jakarta.interceptor.Interceptor;
import lombok.RequiredArgsConstructor;
import org.janus.modules.reliability.port.in.outbox.IRecordEventUseCase;
import org.janus.shared.domain.event.DomainEvent;

@ApplicationScoped
@RequiredArgsConstructor
public class DomainEvents {

    private final IRecordEventUseCase recordEvent;

    /**
     * Comes before the observers that react to the event, which may fire others: the cause goes before the effect.
     */
    void record(@Observes @Priority(Interceptor.Priority.APPLICATION) DomainEvent event) {
        recordEvent.execute(event);
    }
}
