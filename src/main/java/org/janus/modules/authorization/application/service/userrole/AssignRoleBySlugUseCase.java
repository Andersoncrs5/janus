package org.janus.modules.authorization.application.service.userrole;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.janus.modules.authorization.domain.entity.RoleEntity;
import org.janus.modules.authorization.domain.entity.UserRoleEntity;
import org.janus.modules.authorization.port.in.userrole.IAssignRoleBySlugUseCase;
import org.janus.modules.authorization.port.out.RoleRepository;
import org.janus.modules.authorization.port.out.UserRoleRepository;
import org.janus.shared.domain.result.Result;
import org.janus.shared.infrastructure.persistence.tx.ResultTransaction;

import java.util.UUID;

@Slf4j
@ApplicationScoped
@RequiredArgsConstructor
public class AssignRoleBySlugUseCase implements IAssignRoleBySlugUseCase {

    private final RoleRepository roleRepository;
    private final UserRoleRepository repository;

    @Override
    @ResultTransaction
    public Result<Void> execute(UUID userId, String roleSlug) {
        RoleEntity role = roleRepository.findBySlug(roleSlug).orElse(null);
        if (role == null) {
            return Result.notFound("The role '" + roleSlug + "' does not exist");
        }
        if (!repository.existsByUserIdAndRoleId(userId, role.getId())) {
            repository.insert(UserRoleEntity.builder().userId(userId).roleId(role.getId()).build());
            log.info("Role '{}' assigned to the user {}", roleSlug, userId);
        }
        return Result.ok();
    }
}
