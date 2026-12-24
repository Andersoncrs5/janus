package org.janus.modules.reliability.application.service.inbox;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.reliability.port.in.inbox.IDeleteInboxByIdUseCase;
import org.janus.modules.reliability.port.out.InboxRepository;
import org.janus.shared.domain.result.Result;
import org.janus.shared.infrastructure.persistence.tx.ResultTransaction;

import java.util.UUID;

@ApplicationScoped
@RequiredArgsConstructor
public class DeleteInboxByIdUseCase implements IDeleteInboxByIdUseCase {

    private final InboxRepository repository;

    @Override
    @ResultTransaction
    public Result<Void> execute(UUID id) {
        return repository.deleteById(id) == 0
                ? Result.notFound("Inbox record not found for deletion with ID: " + id)
                : Result.success();
    }
}
