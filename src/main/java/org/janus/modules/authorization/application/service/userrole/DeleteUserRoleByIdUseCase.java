package org.janus.modules.authorization.application.service.userrole;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.authorization.port.in.userrole.IDeleteUserRoleByIdUseCase;
import org.janus.modules.authorization.port.in.userrole.IFindRoleNameByIdUseCase;
import org.janus.modules.authorization.port.in.userrole.IFindRoleNamesByUserIdUseCase;
import org.janus.modules.authorization.port.out.UserRoleRepository;
import org.janus.shared.domain.result.Result;
import org.janus.shared.infrastructure.persistence.tx.ResultTransaction;

import java.util.UUID;

@ApplicationScoped
@RequiredArgsConstructor
public class DeleteUserRoleByIdUseCase implements IDeleteUserRoleByIdUseCase {

    private final UserRoleRepository repository;
    private final IFindRoleNameByIdUseCase findRoleNameById;
    private final IFindRoleNamesByUserIdUseCase findRoleNames;

    @Override
    @ResultTransaction
    public Result<Void> execute(UUID id, UUID operatorId) {
        Result<String> roleName = findRoleNameById.execute(id);
        if (roleName.isFailure()) {
            return Result.failure(roleName.getFirstError(), roleName.getStatus());
        }
        if ("MASTER".equalsIgnoreCase(roleName.getData())) {
            return Result.forb("MASTER role cannot be deleted");
        }
        if ("ADMINISTRADOR".equalsIgnoreCase(roleName.getData())
                && !findRoleNames.execute(operatorId).getData().contains("MASTER")) {
            return Result.forb("Only MASTER users can revoke the ADMINISTRADOR role");
        }
        return repository.deleteById(id) == 0 ? Result.notFound("User Role not found") : Result.success();
    }
}
