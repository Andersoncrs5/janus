package org.janus.modules.authorization.application.service.userrole;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.authorization.application.dto.userrole.CreateUserRoleDTO;
import org.janus.modules.authorization.application.mapper.UserRoleMapper;
import org.janus.modules.authorization.domain.entity.RoleEntity;
import org.janus.modules.authorization.domain.entity.UserRoleEntity;
import org.janus.modules.authorization.port.in.role.IFindRoleByIdUseCase;
import org.janus.modules.authorization.port.in.userrole.ICreateUserRoleUseCase;
import org.janus.modules.authorization.port.in.userrole.IFindRoleNamesByUserIdUseCase;
import org.janus.modules.authorization.port.out.UserRoleRepository;
import org.janus.shared.domain.result.Result;
import org.janus.shared.infrastructure.persistence.tx.ResultTransaction;

import java.util.Map;
import java.util.UUID;

import static org.janus.shared.domain.database.ConstraintErrors.guard;

@ApplicationScoped
@RequiredArgsConstructor
public class CreateUserRoleUseCase implements ICreateUserRoleUseCase {

    private final UserRoleRepository repository;
    private final UserRoleMapper mapper;
    private final IFindRoleByIdUseCase findRoleById;
    private final IFindRoleNamesByUserIdUseCase findRoleNames;

    @Override
    @ResultTransaction
    public Result<UserRoleEntity> execute(CreateUserRoleDTO dto, UUID operatorId) {
        if (dto.getUserId().equals(operatorId)) {
            return Result.forb("Cannot assign roles to yourself");
        }
        Result<RoleEntity> found = findRoleById.execute(dto.getRoleId());
        if (found.isFailure()) {
            return Result.failure(found.getFirstError(), found.getStatus());
        }
        RoleEntity role = found.getData();
        if (Boolean.FALSE.equals(role.getActive())) {
            return Result.badRequest("The requested role is inactive");
        }
        if ("MASTER".equalsIgnoreCase(role.getName())) {
            return Result.forb("Assigning the MASTER role is not allowed");
        }
        if ("ADMINISTRADOR".equalsIgnoreCase(role.getName())
                && !findRoleNames.execute(operatorId).getData().contains("MASTER")) {
            return Result.forb("Only MASTER users can assign the ADMINISTRADOR role");
        }
        UserRoleEntity assignment = mapper.toEntity(dto);
        assignment.setAssignedById(operatorId);
        return guard(() -> Result.created(repository.insert(assignment)), Map.of(
                "uk_user_roles_active", Result.conflict("The user already has this role assigned"),
                "fk_user_roles_user", Result.notFound("User not found with ID: '" + dto.getUserId() + "'")));
    }
}
