package org.janus.modules.passkey.application.service.passkey;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Event;
import lombok.RequiredArgsConstructor;
import org.janus.modules.passkey.domain.entity.PasskeyEntity;
import org.janus.modules.passkey.domain.event.PasskeyAdded;
import org.janus.modules.passkey.port.out.PasskeyRepository;
import org.janus.shared.domain.event.DomainEvent;
import org.janus.shared.domain.result.Result;
import org.janus.shared.infrastructure.persistence.tx.ResultTransaction;

import java.util.Map;

import static org.janus.shared.domain.database.ConstraintErrors.guard;

/**
 * Stores a passkey and tells the others about it, or does neither.
 */
@ApplicationScoped
@RequiredArgsConstructor
public class NewPasskeys {

    private static final Map<String, Result<PasskeyEntity>> ERRORS = Map.of("uk_passkeys_credential_id",
            Result.<PasskeyEntity>conflict("This passkey was already added").withCode("passkey_exists"));

    private final PasskeyRepository repository;
    private final Event<DomainEvent> events;

    @ResultTransaction
    public Result<PasskeyEntity> store(PasskeyEntity passkey) {
        return guard(() -> Result.created(repository.insert(passkey)), ERRORS)
                .onSuccess(stored -> events.fire(new PasskeyAdded(stored.getUserId(), stored.getId())));
    }
}
