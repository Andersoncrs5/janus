package org.janus.modules.oauth.application.service.client;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Event;
import lombok.RequiredArgsConstructor;
import org.janus.modules.oauth.application.dto.client.OAuthClientDTO;
import org.janus.modules.oauth.application.dto.client.OAuthClientFilterDTO;
import org.janus.modules.oauth.application.dto.client.OAuthClientSettingsDTO;
import org.janus.modules.oauth.application.mapper.OAuthClientMapper;
import org.janus.modules.oauth.domain.entity.OAuthClientEntity;
import org.janus.modules.oauth.domain.event.OAuthClientChanged;
import org.janus.modules.oauth.port.in.client.IManageOAuthClientsUseCase;
import org.janus.modules.oauth.port.out.OAuthClientRepository;
import org.janus.shared.domain.event.Change;
import org.janus.shared.domain.event.DomainEvent;
import org.janus.shared.domain.event.FieldChange;
import org.janus.shared.domain.page.Page;
import org.janus.shared.domain.result.FieldError;
import org.janus.shared.domain.result.Result;
import org.janus.shared.domain.security.Caller;
import org.janus.shared.infrastructure.json.ChangeFinder;
import org.janus.shared.infrastructure.persistence.tx.ResultTransaction;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@ApplicationScoped
@RequiredArgsConstructor
public class ManageOAuthClientsUseCase implements IManageOAuthClientsUseCase {

    private final OAuthClientRepository repository;
    private final ClientSettingsPolicy policy;
    private final OAuthClientMapper mapper;
    private final ChangeFinder changes;
    private final Event<DomainEvent> events;

    @Override
    public Page<OAuthClientEntity> find(OAuthClientFilterDTO filter) {
        return repository.findAll(filter);
    }

    @Override
    public Result<OAuthClientEntity> findById(UUID id) {
        return repository.findById(id).map(Result::ok).orElseGet(ManageOAuthClientsUseCase::notFound);
    }

    @Override
    @ResultTransaction
    public Result<OAuthClientEntity> update(UUID id, OAuthClientSettingsDTO settings, Caller operator) {
        OAuthClientEntity client = repository.findByIdForUpdate(id).orElse(null);
        if (client == null) {
            return notFound();
        }
        List<FieldError> problems = new ArrayList<>();
        if (settings.clientId() != null && !settings.clientId().equals(client.getClientId())) {
            problems.add(new FieldError("clientId", "cannot change"));
        }
        if (settings.type() != client.getType()) {
            problems.add(new FieldError("type", "cannot change"));
        }
        if (!problems.isEmpty()) {
            return Result.invalid("The request has invalid fields", problems);
        }
        OAuthClientDTO before = mapper.toDTO(client);
        return policy.checkOperator(client, operator)
                .flatMap(allowed -> {
                    mapper.replace(settings, client);
                    return policy.check(client, operator);
                })
                .flatMap(allowed -> Result.ok(repository.save(client)))
                .onSuccess(saved -> tell(saved, changes.between(before, mapper.toDTO(saved))));
    }

    private void tell(OAuthClientEntity client, List<FieldChange> differences) {
        if (!differences.isEmpty()) {
            events.fire(new OAuthClientChanged(client.getId(), client.getClientId(), Change.UPDATED, differences));
        }
    }

    @Override
    @ResultTransaction
    public Result<Void> delete(UUID id, Caller operator) {
        OAuthClientEntity client = repository.findByIdForUpdate(id).orElse(null);
        if (client == null) {
            return notFound();
        }
        return policy.checkOperator(client, operator).onSuccess(allowed -> {
            repository.deleteById(id);
            events.fire(new OAuthClientChanged(id, client.getClientId(), Change.DELETED));
        });
    }

    private static <T> Result<T> notFound() {
        return Result.notFound("Application not found");
    }
}
