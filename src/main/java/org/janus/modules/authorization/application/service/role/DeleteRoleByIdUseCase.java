package org.janus.modules.authorization.application.service.role;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Event;
import lombok.RequiredArgsConstructor;
import org.janus.modules.authorization.domain.entity.RoleEntity;
import org.janus.modules.authorization.domain.event.RoleChanged;
import org.janus.modules.authorization.port.in.role.IDeleteRoleByIdUseCase;
import org.janus.modules.authorization.port.out.RoleRepository;
import org.janus.shared.domain.event.Change;
import org.janus.shared.domain.event.DomainEvent;
import org.janus.shared.domain.result.Result;
import org.janus.shared.infrastructure.persistence.tx.ResultTransaction;

import java.util.UUID;

@ApplicationScoped
@RequiredArgsConstructor
public class DeleteRoleByIdUseCase implements IDeleteRoleByIdUseCase {

    private final RoleRepository repository;
    private final Event<DomainEvent> events;

    @Override
    @ResultTransaction
    public Result<Void> execute(UUID id) {
        RoleEntity role = repository.findByIdForUpdate(id).orElse(null);
        if (role == null) {
            return Result.notFound("Role not found");
        }
        if (role.getIsSystem()) {
            return Result.forbidden("System roles cannot be deleted");
        }
        repository.deleteById(id);
        events.fire(new RoleChanged(id, Change.DELETED));
        return Result.ok();
    }
}
