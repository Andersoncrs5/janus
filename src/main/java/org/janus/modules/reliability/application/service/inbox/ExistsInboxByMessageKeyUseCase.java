package org.janus.modules.reliability.application.service.inbox;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.reliability.port.in.inbox.IExistsInboxByMessageKeyUseCase;
import org.janus.modules.reliability.port.out.InboxRepository;
import org.janus.shared.domain.result.Result;

@ApplicationScoped
@RequiredArgsConstructor
public class ExistsInboxByMessageKeyUseCase implements IExistsInboxByMessageKeyUseCase {

    private final InboxRepository repository;

    @Override
    public Result<Boolean> execute(String messageKey) {
        return Result.success(repository.existsByMessageKey(messageKey));
    }
}
