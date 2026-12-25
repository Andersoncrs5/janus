package org.janus.modules.reliability.application.service.command;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.reliability.application.dto.inbox.InboxFilterDTO;
import org.janus.modules.reliability.domain.inbox.InboxMessage;
import org.janus.modules.reliability.port.in.command.IFindInboxMessagesUseCase;
import org.janus.modules.reliability.port.out.InboxRepository;
import org.janus.shared.domain.page.Page;
import org.janus.shared.domain.result.Result;

import java.util.UUID;

@ApplicationScoped
@RequiredArgsConstructor
public class FindInboxMessagesUseCase implements IFindInboxMessagesUseCase {

    private final InboxRepository repository;

    @Override
    public Page<InboxMessage> findAll(InboxFilterDTO filter) {
        return repository.findAll(filter);
    }

    @Override
    public Result<InboxMessage> findById(UUID id) {
        return repository.findById(id).map(Result::ok).orElseGet(() -> Result.notFound("Inbox message not found"));
    }
}
