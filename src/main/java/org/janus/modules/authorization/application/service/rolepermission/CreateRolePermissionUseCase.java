package org.janus.modules.authorization.application.service.rolepermission;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.authorization.application.dto.rolepermission.CreateRolePermissionDTO;
import org.janus.modules.authorization.application.mapper.RolePermissionMapper;
import org.janus.modules.authorization.domain.entity.RolePermissionEntity;
import org.janus.modules.authorization.port.in.rolepermission.ICreateRolePermissionUseCase;
import org.janus.modules.authorization.port.out.RolePermissionRepository;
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

    @Override
    @ResultTransaction
    public Result<RolePermissionEntity> execute(CreateRolePermissionDTO dto, UUID assignedBy) {
        RolePermissionEntity grant = mapper.toEntity(dto);
        grant.setAssignedBy(assignedBy);
        return guard(() -> Result.created(repository.insert(grant)), Map.of(
                "uk_role_permissions_active", Result.conflict("Permission is already assigned to this role"),
                "fk_role_permissions_role", Result.notFound("Role not found with ID: " + dto.roleId()),
                "fk_role_permissions_permission",
                Result.notFound("Permission not found with ID: " + dto.permissionId())));
    }
}
