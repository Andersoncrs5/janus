package org.janus.modules.authorization.application.service.permission;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Event;
import lombok.RequiredArgsConstructor;
import org.janus.modules.authorization.domain.entity.PermissionEntity;
import org.janus.modules.authorization.domain.event.PermissionChanged;
import org.janus.modules.authorization.port.in.permission.IDeletePermissionByIdUseCase;
import org.janus.modules.authorization.port.out.PermissionRepository;
import org.janus.shared.domain.event.Change;
import org.janus.shared.domain.event.DomainEvent;
import org.janus.shared.domain.result.Result;
import org.janus.shared.infrastructure.persistence.tx.ResultTransaction;

import java.util.UUID;

@ApplicationScoped
@RequiredArgsConstructor
public class DeletePermissionByIdUseCase implements IDeletePermissionByIdUseCase {

    private final PermissionRepository repository;
    private final Event<DomainEvent> events;

    @Override
    @ResultTransaction
    public Result<Void> execute(UUID id) {
        PermissionEntity permission = repository.findByIdForUpdate(id).orElse(null);
        if (permission == null) {
            return Result.notFound("Permission not found");
        }
        if (permission.getIsSystem()) {
            return Result.forbidden("System permissions cannot be deleted");
        }
        repository.deleteById(id);
        events.fire(new PermissionChanged(id, Change.DELETED));
        return Result.ok();
    }
}
