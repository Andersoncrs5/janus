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
import org.janus.shared.domain.security.Caller;
import org.janus.shared.domain.security.OperatorLimits;

import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * Keeps operators from giving, to anybody, more than they have themselves. What counts is what the request may do, because
 * who acts for a user may have only some of their permissions.
 */
@ApplicationScoped
@RequiredArgsConstructor
public class PrivilegeGuard implements OperatorLimits {

    private final IResolveUserAccessUseCase resolveUserAccess;
    private final AccessRepository repository;

    /**
     * A key acts on whom its owner may, because what the key lacks only limits what it does to them. An application has
     * nobody behind it.
     */
    @Override
    public Result<Void> checkUser(UUID userId, Caller operator) {
        return userId.equals(operator.userId())
                ? Result.ok()
                : compare(operator, () -> resolveUserAccess.execute(userId));
    }

    @Override
    public Result<Void> checkProvisioning(UUID userId, Caller operator) {
        return checkOther(userId, operator).flatMap(other ->
                compare(operator, () -> resolveUserAccess.withoutProvisionedGroups(userId)));
    }

    @Override
    public Result<Void> checkLockout(UUID userId, Caller operator) {
        return checkOther(userId, operator).flatMap(other ->
                isAdministrator(resolveUserAccess.withoutProvisionedGroups(userId))
                        && !accessOf(operator).hasRole(SystemRoles.MASTER)
                        ? onlyMaster()
                        : Result.ok());
    }

    /**
     * Whoever gets the key of another system does not get the account behind it too.
     */
    private static Result<Void> checkOther(UUID userId, Caller operator) {
        return userId.equals(operator.userId())
                ? Result.forbidden("A system cannot do this to the account whose key it uses")
                : Result.ok();
    }

    private UserAccess accessOf(Caller operator) {
        return operator.userId() == null ? UserAccess.NONE : resolveUserAccess.execute(operator.userId());
    }

    private static boolean isAdministrator(UserAccess user) {
        return user.hasRole(SystemRoles.MASTER) || user.hasRole(SystemRoles.ADMIN);
    }

    private static Result<Void> onlyMaster() {
        return Result.forbidden("Only a master can do this to an administrator");
    }

    private Result<Void> compare(Caller operator, Supplier<UserAccess> resolveUser) {
        UserAccess owner = accessOf(operator);
        if (owner.hasRole(SystemRoles.MASTER)) {
            return Result.ok();
        }
        UserAccess user = resolveUser.get();
        if (isAdministrator(user)) {
            return onlyMaster();
        }
        Set<String> missing = new TreeSet<>(user.permissions());
        missing.removeAll(operator.userId() == null ? operator.permissions() : owner.permissions());
        return missing.isEmpty() ? Result.ok() : Result.forbidden(
                "You cannot do this to a user who can do more than you: " + String.join(", ", missing));
    }

    /**
     * Whether the operator may give the role to a user.
     */
    public Result<Void> checkAssignment(RoleEntity role, Caller operator) {
        if (role.getSlug().equals(SystemRoles.MASTER)) {
            return Result.forbidden("The master role is assigned only by the configuration");
        }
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
     * Whether the operator may give all of the roles to a user.
     */
    public Result<Void> checkAssignments(List<RoleEntity> roles, Caller operator) {
        return checkAll(roles, role -> checkAssignment(role, operator));
    }

    /**
     * Whether the operator may take all of the roles from a user.
     */
    public Result<Void> checkRevocations(List<RoleEntity> roles, Caller operator) {
        return checkAll(roles, role -> checkRevocation(role, operator));
    }

    private static Result<Void> checkAll(List<RoleEntity> roles, Function<RoleEntity, Result<Void>> check) {
        return roles.stream().map(check).filter(Result::isFailure).findFirst().orElseGet(Result::ok);
    }

    /**
     * Whether the operator may take the role from a user.
     */
    public Result<Void> checkRevocation(RoleEntity role, Caller operator) {
        if (role.getSlug().equals(SystemRoles.MASTER)) {
            return Result.forbidden("The master role cannot be revoked");
        }
        if (role.getSlug().equals(SystemRoles.ADMIN)
                && !operator.hasRole(SystemRoles.MASTER)) {
            return Result.forbidden("Only a master can revoke the admin role");
        }
        return Result.ok();
    }

    /**
     * Whether the operator may decide if the role has the permission.
     */
    public Result<Void> checkGrant(RoleEntity role, PermissionEntity permission, Caller operator) {
        if (role.getSlug().equals(SystemRoles.MASTER)) {
            return Result.forbidden("The permissions of the master role cannot be changed");
        }
        return operator.hasRole(SystemRoles.MASTER) || operator.can(permission.getSlug())
                ? Result.ok()
                : Result.forbidden("You cannot manage a permission that you do not have: " + permission.getSlug());
    }
}
