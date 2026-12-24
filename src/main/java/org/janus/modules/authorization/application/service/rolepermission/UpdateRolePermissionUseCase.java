package org.janus.modules.authorization.application.service.rolepermission;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.authorization.application.dto.rolepermission.UpdateRolePermissionDTO;
import org.janus.modules.authorization.application.mapper.RolePermissionMapper;
import org.janus.modules.authorization.application.service.access.PrivilegeGuard;
import org.janus.modules.authorization.domain.entity.PermissionEntity;
import org.janus.modules.authorization.domain.entity.RoleEntity;
import org.janus.modules.authorization.domain.entity.RolePermissionEntity;
import org.janus.modules.authorization.port.in.rolepermission.IUpdateRolePermissionUseCase;
import org.janus.modules.authorization.port.out.PermissionRepository;
import org.janus.modules.authorization.port.out.RolePermissionRepository;
import org.janus.modules.authorization.port.out.RoleRepository;
import org.janus.shared.domain.result.Result;
import org.janus.shared.infrastructure.persistence.tx.ResultTransaction;

import java.util.UUID;

@ApplicationScoped
@RequiredArgsConstructor
public class UpdateRolePermissionUseCase implements IUpdateRolePermissionUseCase {

    private final RolePermissionRepository repository;
    private final RolePermissionMapper mapper;
    private final RoleRepository roleRepository;
    private final PermissionRepository permissionRepository;
    private final PrivilegeGuard privilegeGuard;

    @Override
    @ResultTransaction
    public Result<RolePermissionEntity> execute(UpdateRolePermissionDTO dto, UUID id, UUID operatorId) {
        RolePermissionEntity grant = repository.findByIdForUpdate(id).orElse(null);
        if (grant == null) {
            return Result.notFound("Role Permission not found");
        }
        RoleEntity role = roleRepository.findByIdWithDeleted(grant.getRoleId()).orElseThrow();
        PermissionEntity permission = permissionRepository.findByIdWithDeleted(grant.getPermissionId()).orElseThrow();
        return privilegeGuard.checkGrant(role, permission, operatorId).flatMap(allowed -> {
            mapper.updateEntityFromDto(dto, grant);
            return Result.ok(repository.save(grant));
        });
    }
}
