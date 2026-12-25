package org.janus.modules.passkey.application.service.passkey;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Event;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.janus.modules.passkey.application.dto.passkey.PasskeyDTO;
import org.janus.modules.passkey.application.dto.passkey.UserPasskeysDTO;
import org.janus.modules.passkey.domain.ceremony.UserHandle;
import org.janus.modules.passkey.domain.entity.PasskeyEntity;
import org.janus.modules.passkey.domain.event.PasskeyRemoved;
import org.janus.modules.passkey.port.in.passkey.IManagePasskeysUseCase;
import org.janus.modules.passkey.port.out.PasskeyRepository;
import org.janus.shared.domain.event.DomainEvent;
import org.janus.shared.domain.result.Result;
import org.janus.shared.infrastructure.persistence.tx.ResultTransaction;

import java.util.UUID;

@ApplicationScoped
@RequiredArgsConstructor
public class ManagePasskeysUseCase implements IManagePasskeysUseCase {

    private final PasskeyRepository repository;
    private final RelyingParty relyingParty;
    private final Event<DomainEvent> events;

    @Override
    public UserPasskeysDTO find(UUID userId) {
        return new UserPasskeysDTO(
                relyingParty.getId(),
                UserHandle.of(userId),
                repository.findByUserId(userId).stream().map(PasskeyDTO::of).toList());
    }

    @Override
    @ResultTransaction
    public Result<PasskeyEntity> rename(UUID userId, UUID id, String name) {
        return find(userId, id).flatMap(passkey -> {
            passkey.setName(name.strip());
            return Result.ok(repository.save(passkey));
        });
    }

    /**
     * Deletes it for good, so that the user can add the same authenticator again.
     */
    @Override
    @ResultTransaction
    public Result<Void> remove(UUID userId, UUID id) {
        return find(userId, id).flatMap(passkey -> {
            repository.deleteForceById(id);
            events.fire(new PasskeyRemoved(userId, id));
            return Result.ok();
        });
    }

    @Override
    @Transactional
    public void removeAll(UUID userId) {
        repository.deleteByUserId(userId);
    }

    private Result<PasskeyEntity> find(UUID userId, UUID id) {
        return repository.findByIdForUpdate(id)
                .filter(passkey -> passkey.getUserId().equals(userId))
                .map(Result::ok)
                .orElseGet(() -> Result.notFound("Passkey not found"));
    }
}
