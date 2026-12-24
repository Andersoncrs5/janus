package org.janus.modules.reliability.application.service.inbox;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.reliability.application.dto.inbox.CreateInboxDTO;
import org.janus.modules.reliability.application.mapper.InboxMapper;
import org.janus.modules.reliability.domain.entity.InboxEntity;
import org.janus.modules.reliability.port.in.inbox.ICreateInboxUseCase;
import org.janus.modules.reliability.port.out.InboxRepository;
import org.janus.shared.domain.result.Result;
import org.janus.shared.infrastructure.persistence.tx.ResultTransaction;

import java.util.Map;

import static org.janus.shared.domain.database.ConstraintErrors.guard;

@ApplicationScoped
@RequiredArgsConstructor
public class CreateInboxUseCase implements ICreateInboxUseCase {

    private final InboxRepository repository;
    private final InboxMapper mapper;

    @Override
    @ResultTransaction
    public Result<InboxEntity> execute(CreateInboxDTO dto) {
        return guard(() -> Result.success(repository.insert(mapper.toEntity(dto))), Map.of(
                "uk_inbox_message_group", Result.conflict("Inbox already exists with message key: '"
                        + dto.messageKey() + "' and group: '" + dto.consumerGroup() + "'")));
    }
}
