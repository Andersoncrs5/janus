package org.janus.modules.authorization.application.service.permission;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Event;
import lombok.RequiredArgsConstructor;
import org.janus.modules.authorization.domain.event.PermissionChanged;
import org.janus.modules.authorization.port.in.permission.IRestorePermissionByIdUseCase;
import org.janus.modules.authorization.port.out.PermissionRepository;
import org.janus.shared.domain.event.Change;
import org.janus.shared.domain.event.DomainEvent;
import org.janus.shared.domain.result.Result;
import org.janus.shared.infrastructure.persistence.tx.ResultTransaction;

import java.util.UUID;

@ApplicationScoped
@RequiredArgsConstructor
public class RestorePermissionByIdUseCase implements IRestorePermissionByIdUseCase {

    private final PermissionRepository repository;
    private final Event<DomainEvent> events;

    @Override
    @ResultTransaction
    public Result<Void> execute(UUID id) {
        if (repository.restoreById(id) == 0) {
            return Result.notFound("Permission not found or not deleted with ID: " + id);
        }
        events.fire(new PermissionChanged(id, Change.CREATED));
        return Result.ok();
    }
}
