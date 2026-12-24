package org.janus.modules.authorization.application.service.rolepermission;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.authorization.application.dto.rolepermission.UpdateRolePermissionDTO;
import org.janus.modules.authorization.application.mapper.RolePermissionMapper;
import org.janus.modules.authorization.domain.entity.RolePermissionEntity;
import org.janus.modules.authorization.port.in.rolepermission.IUpdateRolePermissionUseCase;
import org.janus.modules.authorization.port.out.RolePermissionRepository;
import org.janus.shared.domain.result.Result;
import org.janus.shared.infrastructure.persistence.tx.ResultTransaction;

import java.util.UUID;

@ApplicationScoped
@RequiredArgsConstructor
public class UpdateRolePermissionUseCase implements IUpdateRolePermissionUseCase {

    private final RolePermissionRepository repository;
    private final RolePermissionMapper mapper;

    @Override
    @ResultTransaction
    public Result<RolePermissionEntity> execute(UpdateRolePermissionDTO dto, UUID id) {
        RolePermissionEntity grant = repository.findByIdForUpdate(id).orElse(null);
        if (grant == null) {
            return Result.notFound("Role Permission not found");
        }
        mapper.updateEntityFromDto(dto, grant);
        return Result.ok(repository.save(grant));
    }
}
