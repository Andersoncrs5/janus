package org.janus.modules.authorization.application.service.access;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.authorization.domain.access.SystemRoles;
import org.janus.modules.authorization.domain.access.UserAccess;
import org.janus.modules.authorization.domain.entity.PermissionEntity;
import org.janus.modules.authorization.domain.entity.RoleEntity;
import org.janus.modules.authorization.port.in.access.IResolveUserAccessUseCase;
import org.janus.modules.authorization.port.out.AccessRepository;
import org.janus.shared.domain.result.Result;
import org.janus.shared.domain.security.OperatorLimits;

import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;

/**
 * Keeps operators from giving, to anybody, more than they have themselves.
 */
@ApplicationScoped
@RequiredArgsConstructor
public class PrivilegeGuard implements OperatorLimits {

    private final IResolveUserAccessUseCase resolveUserAccess;
    private final AccessRepository repository;

    @Override
    public Result<Void> checkUser(UUID userId, UUID operatorId) {
        if (userId.equals(operatorId)) {
            return Result.ok();
        }
        UserAccess operator = resolveUserAccess.execute(operatorId);
        if (operator.hasRole(SystemRoles.MASTER)) {
            return Result.ok();
        }
        UserAccess user = resolveUserAccess.execute(userId);
        if (user.hasRole(SystemRoles.MASTER) || user.hasRole(SystemRoles.ADMIN)) {
            return Result.forbidden("Only a master can do this to an administrator");
        }
        Set<String> missing = new TreeSet<>(user.permissions());
        missing.removeAll(operator.permissions());
        return missing.isEmpty() ? Result.ok() : Result.forbidden(
                "You cannot do this to a user who can do more than you: " + String.join(", ", missing));
    }

    /**
     * Whether the operator may give the role to a user.
     */
    public Result<Void> checkAssignment(RoleEntity role, UUID operatorId) {
        if (role.getSlug().equals(SystemRoles.MASTER)) {
            return Result.forbidden("The master role is assigned only by the configuration");
        }
        UserAccess operator = resolveUserAccess.execute(operatorId);
        if (operator.hasRole(SystemRoles.MASTER)) {
            return Result.ok();
        }
        if (role.getSlug().equals(SystemRoles.ADMIN)) {
            return Result.forbidden("Only a master can assign the admin role");
        }
        Set<String> missing = new TreeSet<>(repository.findPermissionsOfRole(role.getId()));
        missing.removeAll(operator.permissions());
        return missing.isEmpty() ? Result.ok() : Result.forbidden(
                "You cannot assign a role with permissions that you do not have: " + String.join(", ", missing));
    }

    /**
     * Whether the operator may take the role from a user.
     */
    public Result<Void> checkRevocation(RoleEntity role, UUID operatorId) {
        if (role.getSlug().equals(SystemRoles.MASTER)) {
            return Result.forbidden("The master role cannot be revoked");
        }
        if (role.getSlug().equals(SystemRoles.ADMIN)
                && !resolveUserAccess.execute(operatorId).hasRole(SystemRoles.MASTER)) {
            return Result.forbidden("Only a master can revoke the admin role");
        }
        return Result.ok();
    }

    /**
     * Whether the operator may decide if the role has the permission.
     */
    public Result<Void> checkGrant(RoleEntity role, PermissionEntity permission, UUID operatorId) {
        if (role.getSlug().equals(SystemRoles.MASTER)) {
            return Result.forbidden("The permissions of the master role cannot be changed");
        }
        UserAccess operator = resolveUserAccess.execute(operatorId);
        return operator.hasRole(SystemRoles.MASTER) || operator.can(permission.getSlug())
                ? Result.ok()
                : Result.forbidden("You cannot manage a permission that you do not have: " + permission.getSlug());
    }
}
