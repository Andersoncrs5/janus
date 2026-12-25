package org.janus.modules.authorization.application.service.access;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.inject.Produces;
import jakarta.inject.Singleton;
import org.janus.modules.authorization.application.dto.access.PermissionsOfRoleDTO;
import org.janus.modules.authorization.application.dto.access.RolesOfUserDTO;
import org.janus.modules.authorization.application.mapper.PermissionMapper;
import org.janus.modules.authorization.application.mapper.RoleMapper;
import org.janus.modules.authorization.port.out.AccessRepository;
import org.janus.modules.authorization.port.out.PermissionRepository;
import org.janus.modules.authorization.port.out.RoleRepository;
import org.janus.shared.domain.event.StateSource;

import java.util.Optional;

/**
 * What other systems need to decide by themselves who may do what.
 */
@ApplicationScoped
public class AccessStates {

    @Produces
    @Singleton
    StateSource roles(RoleRepository repository, RoleMapper mapper) {
        return StateSource.of("role", id -> repository.findById(id).map(mapper::toDTO),
                repository::findIdsAfter);
    }

    @Produces
    @Singleton
    StateSource permissions(PermissionRepository repository, PermissionMapper mapper) {
        return StateSource.of("permission", id -> repository.findById(id).map(mapper::toDTO),
                repository::findIdsAfter);
    }

    @Produces
    @Singleton
    StateSource rolesOfUsers(AccessRepository repository) {
        return StateSource.of("user-role",
                userId -> Optional.of(new RolesOfUserDTO(userId, repository.findAssignedRoles(userId))),
                repository::findUsersWithRoles);
    }

    @Produces
    @Singleton
    StateSource permissionsOfRoles(AccessRepository repository) {
        return StateSource.of("role-permission",
                roleId -> Optional.of(new PermissionsOfRoleDTO(roleId, repository.findGrantedPermissions(roleId))),
                repository::findRolesWithPermissions);
    }
}
