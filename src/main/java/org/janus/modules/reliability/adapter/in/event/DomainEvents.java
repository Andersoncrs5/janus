package org.janus.modules.reliability.adapter.in.event;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;
import lombok.RequiredArgsConstructor;
import org.janus.modules.reliability.port.in.outbox.IRecordEventUseCase;
import org.janus.shared.domain.event.DomainEvent;

@ApplicationScoped
@RequiredArgsConstructor
public class DomainEvents {

    private final IRecordEventUseCase recordEvent;

    void record(@Observes DomainEvent event) {
        recordEvent.execute(event);
    }
}
