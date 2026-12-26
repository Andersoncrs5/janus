package org.janus.modules.authorization.application.service.userrole;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Event;
import lombok.RequiredArgsConstructor;
import org.janus.modules.authorization.application.service.access.PrivilegeGuard;
import org.janus.modules.authorization.domain.entity.RoleEntity;
import org.janus.modules.authorization.domain.entity.UserRoleEntity;
import org.janus.modules.authorization.domain.event.UserRoleChanged;
import org.janus.modules.authorization.port.in.userrole.IDeleteUserRoleByIdUseCase;
import org.janus.modules.authorization.port.out.RoleRepository;
import org.janus.modules.authorization.port.out.UserRoleRepository;
import org.janus.shared.domain.event.Change;
import org.janus.shared.domain.event.DomainEvent;
import org.janus.shared.domain.result.Result;
import org.janus.shared.domain.security.Caller;
import org.janus.shared.infrastructure.persistence.tx.ResultTransaction;

import java.util.UUID;

@ApplicationScoped
@RequiredArgsConstructor
public class DeleteUserRoleByIdUseCase implements IDeleteUserRoleByIdUseCase {

    private final UserRoleRepository repository;
    private final RoleRepository roleRepository;
    private final PrivilegeGuard privilegeGuard;
    private final Event<DomainEvent> events;

    @Override
    @ResultTransaction
    public Result<Void> execute(UUID id, Caller operator) {
        UserRoleEntity assignment = repository.findByIdForUpdate(id).orElse(null);
        if (assignment == null) {
            return Result.notFound("User Role not found");
        }
        RoleEntity role = roleRepository.findByIdWithDeleted(assignment.getRoleId()).orElseThrow();
        return privilegeGuard.checkRevocation(role, operator).flatMap(allowed -> {
            repository.deleteById(id);
            events.fire(new UserRoleChanged(assignment.getUserId(), role.getId(), Change.DELETED));
            return Result.ok();
        });
    }
}
