package org.janus.modules.identity.application.service.user;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Event;
import lombok.RequiredArgsConstructor;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.modules.identity.domain.event.UserActivated;
import org.janus.modules.identity.domain.event.UserDeactivated;
import org.janus.modules.identity.port.out.UserRepository;
import org.janus.shared.domain.event.DomainEvent;
import org.janus.shared.domain.result.Result;
import org.janus.shared.infrastructure.persistence.tx.ResultTransaction;

import java.util.UUID;

/**
 * Decides who may log in.
 */
@ApplicationScoped
@RequiredArgsConstructor
public class UserActivation {

    private final UserRepository repository;
    private final Event<DomainEvent> events;

    @ResultTransaction
    public Result<UserEntity> change(UUID userId, boolean active) {
        UserEntity user = repository.findByIdForUpdate(userId).orElse(null);
        if (user == null) {
            return Result.notFound("User not found");
        }
        if (user.getIsActive() == active) {
            return Result.ok(user);
        }

        user.setIsActive(active);
        repository.save(user);
        events.fire(active ? new UserActivated(userId) : new UserDeactivated(userId));
        return Result.ok(user);
    }
}
