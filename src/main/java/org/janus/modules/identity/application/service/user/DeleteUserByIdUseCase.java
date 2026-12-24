package org.janus.modules.identity.application.service.user;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Event;
import lombok.RequiredArgsConstructor;
import org.janus.modules.identity.domain.event.UserDeactivated;
import org.janus.modules.identity.port.in.user.IDeleteUserByIdUseCase;
import org.janus.modules.identity.port.out.UserRepository;
import org.janus.shared.domain.result.Result;
import org.janus.shared.infrastructure.persistence.tx.ResultTransaction;

import java.util.UUID;

@ApplicationScoped
@RequiredArgsConstructor
public class DeleteUserByIdUseCase implements IDeleteUserByIdUseCase {

    private final UserRepository repository;
    private final Event<UserDeactivated> deactivated;

    @Override
    @ResultTransaction
    public Result<Void> execute(UUID id) {
        if (repository.deleteById(id) == 0) {
            return Result.notFound("User not found");
        }
        deactivated.fire(new UserDeactivated(id));
        return Result.ok();
    }
}
