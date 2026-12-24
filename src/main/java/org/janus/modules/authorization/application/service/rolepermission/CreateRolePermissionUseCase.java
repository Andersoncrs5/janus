package org.janus.modules.authorization.application.service.rolepermission;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Event;
import lombok.RequiredArgsConstructor;
import org.janus.modules.authorization.application.dto.rolepermission.CreateRolePermissionDTO;
import org.janus.modules.authorization.application.mapper.RolePermissionMapper;
import org.janus.modules.authorization.application.service.access.PrivilegeGuard;
import org.janus.modules.authorization.domain.entity.PermissionEntity;
import org.janus.modules.authorization.domain.entity.RoleEntity;
import org.janus.modules.authorization.domain.entity.RolePermissionEntity;
import org.janus.modules.authorization.domain.event.RolePermissionChanged;
import org.janus.modules.authorization.port.in.rolepermission.ICreateRolePermissionUseCase;
import org.janus.modules.authorization.port.out.PermissionRepository;
import org.janus.modules.authorization.port.out.RolePermissionRepository;
import org.janus.modules.authorization.port.out.RoleRepository;
import org.janus.shared.domain.event.Change;
import org.janus.shared.domain.event.DomainEvent;
import org.janus.shared.domain.result.Result;
import org.janus.shared.infrastructure.persistence.tx.ResultTransaction;

import java.util.Map;
import java.util.UUID;

import static org.janus.shared.domain.database.ConstraintErrors.guard;

@ApplicationScoped
@RequiredArgsConstructor
public class CreateRolePermissionUseCase implements ICreateRolePermissionUseCase {

    private final RolePermissionRepository repository;
    private final RolePermissionMapper mapper;
    private final RoleRepository roleRepository;
    private final PermissionRepository permissionRepository;
    private final PrivilegeGuard privilegeGuard;
    private final Event<DomainEvent> events;

    @Override
    @ResultTransaction
    public Result<RolePermissionEntity> execute(CreateRolePermissionDTO dto, UUID operatorId) {
        RoleEntity role = roleRepository.findById(dto.roleId()).orElse(null);
        if (role == null) {
            return Result.notFound("Role not found with ID: " + dto.roleId());
        }
        PermissionEntity permission = permissionRepository.findById(dto.permissionId()).orElse(null);
        if (permission == null) {
            return Result.notFound("Permission not found with ID: " + dto.permissionId());
        }
        return privilegeGuard.checkGrant(role, permission, operatorId).flatMap(allowed -> grant(dto, operatorId));
    }

    private Result<RolePermissionEntity> grant(CreateRolePermissionDTO dto, UUID operatorId) {
        RolePermissionEntity grant = mapper.toEntity(dto);
        grant.setAssignedBy(operatorId);
        return guard(() -> Result.created(repository.insert(grant)), Map.of(
                "uk_role_permissions_active", Result.conflict("Permission is already assigned to this role")))
                .onSuccess(granted -> events.fire(
                        new RolePermissionChanged(dto.roleId(), dto.permissionId(), Change.CREATED)));
    }
}
