package org.janus.modules.authorization.application.service.rolepermission;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.authorization.domain.entity.RolePermissionEntity;
import org.janus.modules.authorization.port.in.rolepermission.IDeleteRolePermissionByIdUseCase;
import org.janus.modules.authorization.port.out.RolePermissionRepository;
import org.janus.shared.domain.result.Result;
import org.janus.shared.infrastructure.persistence.tx.ResultTransaction;

import java.util.UUID;

@ApplicationScoped
@RequiredArgsConstructor
public class DeleteRolePermissionByIdUseCase implements IDeleteRolePermissionByIdUseCase {

    private final RolePermissionRepository repository;

    @Override
    @ResultTransaction
    public Result<RolePermissionEntity> execute(UUID id) {
        return repository.deleteById(id) == 0 ? Result.notFound("Role Permission not found") : Result.success();
    }
}
