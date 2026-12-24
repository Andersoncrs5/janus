package org.janus.modules.apikey.application.service.key;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.apikey.application.dto.key.ApiKeyFilterDTO;
import org.janus.modules.apikey.domain.entity.ApiKeyEntity;
import org.janus.modules.apikey.port.in.key.IAdministerApiKeysUseCase;
import org.janus.modules.apikey.port.in.key.IManageApiKeysUseCase;
import org.janus.modules.apikey.port.out.ApiKeyRepository;
import org.janus.shared.domain.page.Page;
import org.janus.shared.domain.result.Result;
import org.janus.shared.domain.security.Caller;
import org.janus.shared.domain.security.OperatorLimits;
import org.janus.shared.infrastructure.persistence.tx.ResultTransaction;

import java.util.UUID;

@ApplicationScoped
@RequiredArgsConstructor
public class AdministerApiKeysUseCase implements IAdministerApiKeysUseCase {

    private final ApiKeyRepository repository;
    private final IManageApiKeysUseCase apiKeys;
    private final OperatorLimits limits;

    @Override
    public Page<ApiKeyEntity> find(ApiKeyFilterDTO filter) {
        return repository.findAll(filter);
    }

    @Override
    @ResultTransaction
    public Result<Void> revoke(UUID id, Caller operator) {
        ApiKeyEntity key = repository.findById(id).orElse(null);
        if (key == null) {
            return Result.notFound("API key not found");
        }
        return limits.checkUser(key.getUserId(), operator)
                .flatMap(allowed -> apiKeys.revoke(key.getUserId(), id));
    }
}
