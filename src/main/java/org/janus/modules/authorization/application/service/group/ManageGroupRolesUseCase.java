package org.janus.modules.authorization.application.service.group;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Event;
import lombok.RequiredArgsConstructor;
import org.janus.modules.authorization.application.service.access.PrivilegeGuard;
import org.janus.modules.authorization.domain.entity.RoleEntity;
import org.janus.modules.authorization.domain.event.GroupRoleGiven;
import org.janus.modules.authorization.domain.event.GroupRoleTaken;
import org.janus.modules.authorization.port.in.group.IManageGroupRolesUseCase;
import org.janus.modules.authorization.port.out.GroupRepository;
import org.janus.modules.authorization.port.out.RoleRepository;
import org.janus.shared.domain.event.DomainEvent;
import org.janus.shared.domain.result.Result;
import org.janus.shared.domain.security.Caller;
import org.janus.shared.infrastructure.persistence.tx.ResultTransaction;

import java.util.List;
import java.util.UUID;

@ApplicationScoped
@RequiredArgsConstructor
public class ManageGroupRolesUseCase implements IManageGroupRolesUseCase {

    private final GroupRepository repository;
    private final RoleRepository roles;
    private final PrivilegeGuard privilegeGuard;
    private final Event<DomainEvent> events;

    @Override
    public Result<List<RoleEntity>> findAll(UUID groupId) {
        return repository.existsById(groupId)
                ? Result.ok(roles.findByGroupId(groupId))
                : GroupConstraints.unknown();
    }

    @Override
    @ResultTransaction
    public Result<Void> give(UUID groupId, UUID roleId, Caller operator) {
        if (operator.userId() != null && repository.isMember(groupId, operator.userId())) {
            return Result.forbidden("Cannot give roles to a group where you are");
        }
        return find(groupId, roleId)
                .flatMap(role -> role.getIsActive()
                        ? privilegeGuard.checkAssignment(role, operator)
                        : Result.badRequest("The requested role is inactive"))
                .onSuccess(allowed -> {
                    if (repository.addRole(groupId, roleId, operator.userId())) {
                        events.fire(new GroupRoleGiven(groupId, roleId));
                    }
                });
    }

    @Override
    @ResultTransaction
    public Result<Void> take(UUID groupId, UUID roleId, Caller operator) {
        return find(groupId, roleId)
                .flatMap(role -> privilegeGuard.checkRevocation(role, operator))
                .flatMap(allowed -> {
                    if (!repository.removeRole(groupId, roleId)) {
                        return Result.notFound("The group does not give this role");
                    }
                    events.fire(new GroupRoleTaken(groupId, roleId));
                    return Result.ok();
                });
    }

    /**
     * Nobody gets into the group or out of it until the change is done.
     */
    private Result<RoleEntity> find(UUID groupId, UUID roleId) {
        if (repository.findByIdForUpdate(groupId).isEmpty()) {
            return GroupConstraints.unknown();
        }
        return roles.findById(roleId).map(Result::ok).orElseGet(() -> Result.notFound("Role not found"));
    }
}
