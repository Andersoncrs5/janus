package org.janus.modules.authorization.application.service.userrole;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Event;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.janus.modules.authorization.domain.entity.RoleEntity;
import org.janus.modules.authorization.domain.entity.UserRoleEntity;
import org.janus.modules.authorization.domain.event.UserRoleChanged;
import org.janus.modules.authorization.port.in.userrole.IAssignRoleBySlugUseCase;
import org.janus.modules.authorization.port.out.RoleRepository;
import org.janus.modules.authorization.port.out.UserRoleRepository;
import org.janus.shared.domain.event.Change;
import org.janus.shared.domain.event.DomainEvent;
import org.janus.shared.domain.result.Result;
import org.janus.shared.infrastructure.persistence.tx.ResultTransaction;

import java.util.UUID;

@Slf4j
@ApplicationScoped
@RequiredArgsConstructor
public class AssignRoleBySlugUseCase implements IAssignRoleBySlugUseCase {

    private final RoleRepository roleRepository;
    private final UserRoleRepository repository;
    private final Event<DomainEvent> events;

    @Override
    @ResultTransaction
    public Result<Void> execute(UUID userId, String roleSlug) {
        RoleEntity role = roleRepository.findBySlug(roleSlug).orElse(null);
        if (role == null) {
            return Result.notFound("The role '" + roleSlug + "' does not exist");
        }
        if (!repository.existsByUserIdAndRoleId(userId, role.getId())) {
            repository.insert(UserRoleEntity.builder().userId(userId).roleId(role.getId()).build());
            events.fire(new UserRoleChanged(userId, role.getId(), Change.CREATED));
            log.info("Role '{}' assigned to the user {}", roleSlug, userId);
        }
        return Result.ok();
    }
}
