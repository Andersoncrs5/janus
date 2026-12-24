package org.janus.modules.authorization.application.service.permission;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.authorization.application.dto.permission.CreatePermissionDTO;
import org.janus.modules.authorization.application.dto.rolepermission.CreateRolePermissionDTO;
import org.janus.modules.authorization.application.mapper.PermissionMapper;
import org.janus.modules.authorization.domain.entity.PermissionEntity;
import org.janus.modules.authorization.domain.entity.RoleEntity;
import org.janus.modules.authorization.domain.entity.RolePermissionEntity;
import org.janus.modules.authorization.port.in.permission.ICreatePermissionUseCase;
import org.janus.modules.authorization.port.in.role.IFindRoleByNameUseCase;
import org.janus.modules.authorization.port.in.rolepermission.ICreateRolePermissionUseCase;
import org.janus.modules.authorization.port.out.PermissionRepository;
import org.janus.shared.domain.enums.permission.PermissionEffectEnum;
import org.janus.shared.domain.result.Result;
import org.janus.shared.infrastructure.persistence.tx.ResultTransaction;

import java.util.UUID;

import static org.janus.shared.domain.database.ConstraintErrors.guard;

@ApplicationScoped
@RequiredArgsConstructor
public class CreatePermissionUseCase implements ICreatePermissionUseCase {

    private final IFindRoleByNameUseCase findRoleByName;
    private final ICreateRolePermissionUseCase createRolePermission;
    private final PermissionRepository repository;
    private final PermissionMapper mapper;

    @Override
    @ResultTransaction
    public Result<PermissionEntity> execute(CreatePermissionDTO dto, UUID createdBy) {
        PermissionEntity permission = mapper.toEntity(dto);
        permission.setCreatedBy(createdBy);
        Result<PermissionEntity> created =
                guard(() -> Result.created(repository.insert(permission)), PermissionConstraints.ERRORS);
        if (created.isSuccess()) {
            grantToMaster(created.getData());
        }
        return created;
    }

    private void grantToMaster(PermissionEntity permission) {
        Result<RoleEntity> master = findRoleByName.execute("MASTER");
        if (master.isFailure()) {
            throw new IllegalStateException("The MASTER role does not exist");
        }
        Result<RolePermissionEntity> grant = createRolePermission.execute(new CreateRolePermissionDTO(
                master.getData().getId(), permission.getId(), PermissionEffectEnum.ALLOW, null, null
        ), permission.getCreatedBy());
        if (grant.isFailure()) {
            throw new IllegalStateException("Could not grant the permission to MASTER: " + grant.getFirstError());
        }
    }
}
