package org.janus.modules.authorization.application.service.permission;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Event;
import lombok.RequiredArgsConstructor;
import org.janus.modules.authorization.application.dto.permission.CreatePermissionDTO;
import org.janus.modules.authorization.application.mapper.PermissionMapper;
import org.janus.modules.authorization.domain.access.SystemRoles;
import org.janus.modules.authorization.domain.entity.PermissionEntity;
import org.janus.modules.authorization.domain.entity.RolePermissionEntity;
import org.janus.modules.authorization.domain.event.PermissionChanged;
import org.janus.modules.authorization.port.in.permission.ICreatePermissionUseCase;
import org.janus.modules.authorization.port.out.PermissionRepository;
import org.janus.modules.authorization.port.out.RolePermissionRepository;
import org.janus.modules.authorization.port.out.RoleRepository;
import org.janus.shared.domain.event.Change;
import org.janus.shared.domain.event.DomainEvent;
import org.janus.shared.domain.result.Result;
import org.janus.shared.infrastructure.persistence.tx.ResultTransaction;

import java.util.UUID;

import static org.janus.shared.domain.database.ConstraintErrors.guard;

@ApplicationScoped
@RequiredArgsConstructor
public class CreatePermissionUseCase implements ICreatePermissionUseCase {

    private final PermissionRepository repository;
    private final PermissionMapper mapper;
    private final RoleRepository roleRepository;
    private final RolePermissionRepository rolePermissionRepository;
    private final Event<DomainEvent> events;

    @Override
    @ResultTransaction
    public Result<PermissionEntity> execute(CreatePermissionDTO dto, UUID createdBy) {
        PermissionEntity permission = mapper.toEntity(dto);
        permission.setCreatedBy(createdBy);
        return guard(() -> Result.created(repository.insert(permission)), PermissionConstraints.ERRORS)
                .onSuccess(created -> {
                    grantToMaster(created);
                    events.fire(new PermissionChanged(created.getId(), Change.CREATED));
                });
    }

    /**
     * The master role always has every permission.
     */
    private void grantToMaster(PermissionEntity permission) {
        UUID masterId = roleRepository.findBySlug(SystemRoles.MASTER)
                .orElseThrow(() -> new IllegalStateException("The master role does not exist"))
                .getId();
        rolePermissionRepository.insert(RolePermissionEntity.builder()
                .roleId(masterId)
                .permissionId(permission.getId())
                .assignedBy(permission.getCreatedBy())
                .build());
    }
}
