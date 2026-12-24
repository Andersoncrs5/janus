package org.janus.modules.authorization.application.service.userrole;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Event;
import lombok.RequiredArgsConstructor;
import org.janus.modules.authorization.application.dto.userrole.CreateUserRoleDTO;
import org.janus.modules.authorization.application.mapper.UserRoleMapper;
import org.janus.modules.authorization.application.service.access.PrivilegeGuard;
import org.janus.modules.authorization.domain.entity.RoleEntity;
import org.janus.modules.authorization.domain.entity.UserRoleEntity;
import org.janus.modules.authorization.domain.event.UserRoleChanged;
import org.janus.modules.authorization.port.in.userrole.ICreateUserRoleUseCase;
import org.janus.modules.authorization.port.out.RoleRepository;
import org.janus.modules.authorization.port.out.UserRoleRepository;
import org.janus.shared.domain.event.Change;
import org.janus.shared.domain.event.DomainEvent;
import org.janus.shared.domain.result.Result;
import org.janus.shared.domain.security.Caller;
import org.janus.shared.infrastructure.persistence.tx.ResultTransaction;

import java.util.Map;

import static org.janus.shared.domain.database.ConstraintErrors.guard;

@ApplicationScoped
@RequiredArgsConstructor
public class CreateUserRoleUseCase implements ICreateUserRoleUseCase {

    private final UserRoleRepository repository;
    private final UserRoleMapper mapper;
    private final RoleRepository roleRepository;
    private final PrivilegeGuard privilegeGuard;
    private final Event<DomainEvent> events;

    @Override
    @ResultTransaction
    public Result<UserRoleEntity> execute(CreateUserRoleDTO dto, Caller operator) {
        if (dto.userId().equals(operator.userId())) {
            return Result.forbidden("Cannot assign roles to yourself");
        }
        RoleEntity role = roleRepository.findById(dto.roleId()).orElse(null);
        if (role == null) {
            return Result.notFound("Role not found");
        }
        if (!role.getIsActive()) {
            return Result.badRequest("The requested role is inactive");
        }
        return privilegeGuard.checkAssignment(role, operator).flatMap(allowed -> assign(dto, operator));
    }

    private Result<UserRoleEntity> assign(CreateUserRoleDTO dto, Caller operator) {
        UserRoleEntity assignment = mapper.toEntity(dto);
        assignment.setAssignedById(operator.userId());
        return guard(() -> Result.created(repository.insert(assignment)), Map.of(
                "uk_user_roles_active", Result.conflict("The user already has this role assigned"),
                "fk_user_roles_user", Result.notFound("User not found with ID: '" + dto.userId() + "'")))
                .onSuccess(assigned -> events.fire(
                        new UserRoleChanged(dto.userId(), dto.roleId(), Change.CREATED)));
    }
}
