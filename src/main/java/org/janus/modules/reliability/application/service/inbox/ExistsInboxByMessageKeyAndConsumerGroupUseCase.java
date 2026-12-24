package org.janus.modules.reliability.application.service.inbox;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.reliability.port.in.inbox.IExistsInboxByMessageKeyAndConsumerGroupUseCase;
import org.janus.modules.reliability.port.out.InboxRepository;

@ApplicationScoped
@RequiredArgsConstructor
public class ExistsInboxByMessageKeyAndConsumerGroupUseCase implements IExistsInboxByMessageKeyAndConsumerGroupUseCase {

    private final InboxRepository repository;

    @Override
    public boolean execute(String messageKey, String consumerGroup) {
        return repository.existsByMessageKeyAndConsumerGroup(messageKey, consumerGroup);
    }
}
