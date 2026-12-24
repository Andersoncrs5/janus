package org.janus.modules.identity.application.service.user;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Event;
import lombok.RequiredArgsConstructor;
import org.janus.modules.identity.application.dto.user.UpdateUserDTO;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.modules.identity.domain.event.UserActivated;
import org.janus.modules.identity.domain.event.UserDeactivated;
import org.janus.modules.identity.port.in.credential.ISetPasswordUseCase;
import org.janus.modules.identity.port.in.user.IAdministerUsersUseCase;
import org.janus.modules.identity.port.in.user.IChangeEmailUseCase;
import org.janus.modules.identity.port.in.user.IDeleteUserByIdUseCase;
import org.janus.modules.identity.port.in.user.IUpdateUserUseCase;
import org.janus.modules.identity.port.out.UserRepository;
import org.janus.shared.domain.event.DomainEvent;
import org.janus.shared.domain.result.Result;
import org.janus.shared.domain.security.Caller;
import org.janus.shared.domain.security.OperatorLimits;
import org.janus.shared.infrastructure.persistence.tx.ResultTransaction;

import java.util.UUID;

@ApplicationScoped
@RequiredArgsConstructor
public class AdministerUsersUseCase implements IAdministerUsersUseCase {

    private final OperatorLimits limits;
    private final UserRepository repository;
    private final IUpdateUserUseCase updateUser;
    private final IDeleteUserByIdUseCase deleteUser;
    private final ISetPasswordUseCase setPassword;
    private final IChangeEmailUseCase changeEmail;
    private final Event<DomainEvent> events;

    @Override
    @ResultTransaction
    public Result<UserEntity> update(UUID userId, UpdateUserDTO dto, Caller operator) {
        return limits.checkUser(userId, operator).flatMap(allowed -> updateUser.execute(userId, dto));
    }

    @Override
    @ResultTransaction
    public Result<Void> delete(UUID userId, Caller operator) {
        return limits.checkUser(userId, operator).flatMap(allowed -> deleteUser.execute(userId));
    }

    @Override
    @ResultTransaction
    public Result<UserEntity> activate(UUID userId, Caller operator) {
        return limits.checkUser(userId, operator).flatMap(allowed -> change(userId, true));
    }

    @Override
    @ResultTransaction
    public Result<UserEntity> deactivate(UUID userId, Caller operator) {
        if (userId.equals(operator.userId())) {
            return Result.forbidden("You cannot deactivate your own account");
        }
        return limits.checkUser(userId, operator).flatMap(allowed -> change(userId, false));
    }

    private Result<UserEntity> change(UUID userId, boolean active) {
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

    @Override
    @ResultTransaction
    public Result<Void> setPassword(UUID userId, String password, Caller operator) {
        if (userId.equals(operator.userId())) {
            return Result.forbidden("Change your own password with the current one");
        }
        return limits.checkUser(userId, operator).flatMap(allowed -> setPassword.execute(userId, password));
    }

    /**
     * It is not one transaction, because nothing changes until somebody uses the link.
     */
    @Override
    public Result<Void> changeEmail(UUID userId, String email, Caller operator) {
        return limits.checkUser(userId, operator).flatMap(allowed -> changeEmail.execute(userId, email));
    }
}
