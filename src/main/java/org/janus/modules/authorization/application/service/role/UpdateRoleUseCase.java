package org.janus.modules.authorization.application.service.role;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Event;
import lombok.RequiredArgsConstructor;
import org.janus.modules.authorization.application.dto.role.UpdateRoleDTO;
import org.janus.modules.authorization.application.mapper.RoleMapper;
import org.janus.modules.authorization.domain.entity.RoleEntity;
import org.janus.modules.authorization.domain.event.RoleChanged;
import org.janus.modules.authorization.port.in.role.IUpdateRoleUseCase;
import org.janus.modules.authorization.port.out.RoleRepository;
import org.janus.shared.domain.event.Change;
import org.janus.shared.domain.event.DomainEvent;
import org.janus.shared.domain.result.Result;
import org.janus.shared.infrastructure.persistence.tx.ResultTransaction;

import java.util.UUID;

import static org.janus.shared.domain.database.ConstraintErrors.guard;

@ApplicationScoped
@RequiredArgsConstructor
public class UpdateRoleUseCase implements IUpdateRoleUseCase {

    private final RoleRepository repository;
    private final RoleMapper mapper;
    private final Event<DomainEvent> events;

    @Override
    @ResultTransaction
    public Result<RoleEntity> execute(UUID id, UpdateRoleDTO dto) {
        RoleEntity role = repository.findByIdForUpdate(id).orElse(null);
        if (role == null) {
            return Result.notFound("Role not found");
        }
        if (role.getIsSystem()) {
            return Result.forbidden("System roles cannot be changed");
        }
        mapper.updateEntityFromDto(dto, role);
        return guard(() -> Result.ok(repository.save(role)), RoleConstraints.ERRORS)
                .onSuccess(saved -> events.fire(new RoleChanged(id, Change.UPDATED)));
    }
}
