package org.janus.modules.apikey.application.service.key;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Event;
import lombok.RequiredArgsConstructor;
import org.janus.modules.apikey.domain.entity.ApiKeyEntity;
import org.janus.modules.apikey.domain.event.ApiKeyExpiring;
import org.janus.modules.apikey.port.in.key.IWarnOfExpiringKeysUseCase;
import org.janus.modules.apikey.port.out.ApiKeyRepository;
import org.janus.shared.domain.event.DomainEvent;
import org.janus.shared.infrastructure.persistence.tx.ResultTransaction;
import org.janus.shared.infrastructure.properties.ApiKeyProperties;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.List;

@ApplicationScoped
@RequiredArgsConstructor
public class WarnOfExpiringKeysUseCase implements IWarnOfExpiringKeysUseCase {

    private final ApiKeyRepository repository;
    private final Event<DomainEvent> events;
    private final ApiKeyProperties properties;
    private final Clock clock;

    @Override
    @ResultTransaction
    public int execute() {
        List<ApiKeyEntity> expiring = repository.markExpiring(OffsetDateTime.now(clock), properties.warnAhead());
        expiring.forEach(key -> events.fire(
                new ApiKeyExpiring(key.getUserId(), key.getId(), key.getStart(), key.getExpiresAt())));
        return expiring.size();
    }
}
