package org.janus.modules.identity.application.service.personal;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Event;
import lombok.RequiredArgsConstructor;
import org.janus.modules.identity.domain.event.UserErased;
import org.janus.modules.identity.port.in.user.IDeleteUserByIdUseCase;
import org.janus.modules.identity.port.out.PersonalDataRepository;
import org.janus.modules.identity.port.out.UserRepository;
import org.janus.shared.domain.event.DomainEvent;
import org.janus.shared.domain.result.Result;
import org.janus.shared.infrastructure.persistence.tx.ResultTransaction;

import java.util.UUID;

/**
 * Forgets users. Nobody is forgotten who was not deleted first, so that what ends with the account ends as always.
 */
@ApplicationScoped
@RequiredArgsConstructor
public class ErasedUsers {

    private final UserRepository users;
    private final IDeleteUserByIdUseCase deleteUser;
    private final PersonalDataRepository personalData;
    private final Event<DomainEvent> events;

    @ResultTransaction
    public Result<Void> add(UUID userId) {
        if (users.existsById(userId)) {
            deleteUser.execute(userId);
        }
        if (!users.isWaitingForErasure(userId)) {
            return Result.notFound("User not found");
        }
        personalData.erase(userId);
        events.fire(new UserErased(userId));
        return Result.ok();
    }
}
