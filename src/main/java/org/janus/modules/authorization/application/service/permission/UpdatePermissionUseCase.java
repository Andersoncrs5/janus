package org.janus.modules.authorization.application.service.permission;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Event;
import lombok.RequiredArgsConstructor;
import org.janus.modules.authorization.application.dto.permission.UpdatePermissionDTO;
import org.janus.modules.authorization.application.mapper.PermissionMapper;
import org.janus.modules.authorization.domain.entity.PermissionEntity;
import org.janus.modules.authorization.domain.event.PermissionChanged;
import org.janus.modules.authorization.port.in.permission.IUpdatePermissionUseCase;
import org.janus.modules.authorization.port.out.PermissionRepository;
import org.janus.shared.domain.event.Change;
import org.janus.shared.domain.event.DomainEvent;
import org.janus.shared.domain.result.Result;
import org.janus.shared.infrastructure.persistence.tx.ResultTransaction;

import java.util.UUID;

import static org.janus.shared.domain.database.ConstraintErrors.guard;

@ApplicationScoped
@RequiredArgsConstructor
public class UpdatePermissionUseCase implements IUpdatePermissionUseCase {

    private final PermissionRepository repository;
    private final PermissionMapper mapper;
    private final Event<DomainEvent> events;

    @Override
    @ResultTransaction
    public Result<PermissionEntity> execute(UpdatePermissionDTO dto, UUID id) {
        PermissionEntity permission = repository.findByIdForUpdate(id).orElse(null);
        if (permission == null) {
            return Result.notFound("Permission not found");
        }
        if (permission.getIsSystem()) {
            return Result.forbidden("System permissions cannot be changed");
        }
        mapper.updateEntityFromDto(dto, permission);
        return guard(() -> Result.ok(repository.save(permission)), PermissionConstraints.ERRORS)
                .onSuccess(saved -> events.fire(new PermissionChanged(id, Change.UPDATED)));
    }
}
