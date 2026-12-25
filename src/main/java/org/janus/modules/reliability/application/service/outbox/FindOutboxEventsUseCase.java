package org.janus.modules.reliability.application.service.outbox;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.reliability.application.dto.outbox.OutboxEventDTO;
import org.janus.modules.reliability.application.dto.outbox.OutboxFilterDTO;
import org.janus.modules.reliability.domain.outbox.OutboxEntry;
import org.janus.modules.reliability.domain.outbox.OutboxEvent;
import org.janus.modules.reliability.port.in.outbox.IFindOutboxEventsUseCase;
import org.janus.modules.reliability.port.out.OutboxRepository;
import org.janus.shared.domain.page.Page;
import org.janus.shared.domain.result.Result;
import org.janus.shared.infrastructure.json.JsonCodec;

import java.util.UUID;

@ApplicationScoped
@RequiredArgsConstructor
public class FindOutboxEventsUseCase implements IFindOutboxEventsUseCase {

    private final OutboxRepository repository;
    private final JsonCodec json;

    @Override
    public Page<OutboxEventDTO> findAll(OutboxFilterDTO filter) {
        return repository.findAll(filter).map(entry -> OutboxEventDTO.of(entry, null));
    }

    @Override
    public Result<OutboxEventDTO> findById(UUID id) {
        return repository.findById(id).map(this::withData).map(Result::ok)
                .orElseGet(() -> Result.notFound("Event not found"));
    }

    private OutboxEventDTO withData(OutboxEntry entry) {
        OutboxEvent event = entry.event();
        return OutboxEventDTO.of(entry, event.isReadable() ? json.fieldsIn(event.data()) : null);
    }
}
