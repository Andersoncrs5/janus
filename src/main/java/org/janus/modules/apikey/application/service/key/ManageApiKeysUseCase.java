package org.janus.modules.apikey.application.service.key;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Event;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.janus.modules.apikey.domain.entity.ApiKeyEntity;
import org.janus.modules.apikey.domain.event.ApiKeyRevoked;
import org.janus.modules.apikey.port.in.key.IManageApiKeysUseCase;
import org.janus.modules.apikey.port.out.ApiKeyRepository;
import org.janus.shared.domain.event.DomainEvent;
import org.janus.shared.domain.result.Result;
import org.janus.shared.infrastructure.persistence.tx.ResultTransaction;

import java.util.List;
import java.util.UUID;

@ApplicationScoped
@RequiredArgsConstructor
public class ManageApiKeysUseCase implements IManageApiKeysUseCase {

    private final ApiKeyRepository repository;
    private final Event<DomainEvent> events;

    @Override
    public List<ApiKeyEntity> find(UUID userId) {
        return repository.findByUserId(userId);
    }

    @Override
    @ResultTransaction
    public Result<Void> revoke(UUID userId, UUID id) {
        if (repository.findByIdForUpdate(id).filter(key -> key.getUserId().equals(userId)).isEmpty()) {
            return Result.notFound("API key not found");
        }
        repository.deleteById(id);
        events.fire(new ApiKeyRevoked(userId, id));
        return Result.ok();
    }

    @Override
    @Transactional
    public void revokeAll(UUID userId) {
        List<UUID> ids = repository.findByUserId(userId).stream().map(ApiKeyEntity::getId).toList();
        repository.deleteAllById(ids);
        ids.forEach(id -> events.fire(new ApiKeyRevoked(userId, id)));
    }
}
