package org.janus.modules.authorization.application.service.access;

import jakarta.annotation.Nullable;
import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.authorization.application.dto.rolepermission.CreateRolePermissionDTO;
import org.janus.modules.authorization.application.dto.userrole.CreateUserRoleDTO;
import org.janus.modules.authorization.domain.entity.PermissionEntity;
import org.janus.modules.authorization.domain.entity.RoleEntity;
import org.janus.modules.authorization.port.in.access.IManageAccessBySlugUseCase;
import org.janus.modules.authorization.port.in.rolepermission.ICreateRolePermissionUseCase;
import org.janus.modules.authorization.port.in.rolepermission.IDeleteRolePermissionByIdUseCase;
import org.janus.modules.authorization.port.in.userrole.ICreateUserRoleUseCase;
import org.janus.modules.authorization.port.in.userrole.IDeleteUserRoleByIdUseCase;
import org.janus.modules.authorization.port.out.PermissionRepository;
import org.janus.modules.authorization.port.out.RolePermissionRepository;
import org.janus.modules.authorization.port.out.RoleRepository;
import org.janus.modules.authorization.port.out.UserRoleRepository;
import org.janus.shared.domain.enums.permission.PermissionEffectEnum;
import org.janus.shared.domain.result.Result;
import org.janus.shared.domain.security.Caller;
import org.janus.shared.infrastructure.persistence.tx.ResultTransaction;

import java.time.OffsetDateTime;
import java.util.UUID;

@ApplicationScoped
@RequiredArgsConstructor
public class ManageAccessBySlugUseCase implements IManageAccessBySlugUseCase {

    private final RoleRepository roles;
    private final PermissionRepository permissions;
    private final UserRoleRepository userRoles;
    private final RolePermissionRepository rolePermissions;
    private final ICreateUserRoleUseCase createUserRole;
    private final IDeleteUserRoleByIdUseCase deleteUserRole;
    private final ICreateRolePermissionUseCase createRolePermission;
    private final IDeleteRolePermissionByIdUseCase deleteRolePermission;

    @Override
    @ResultTransaction
    public Result<UUID> giveRole(UUID userId, String role, @Nullable OffsetDateTime expiresAt, Caller operator) {
        return role(role).flatMap(found ->
                createUserRole.execute(new CreateUserRoleDTO(userId, found.getId(), expiresAt), operator)
                        .withData(userId));
    }

    @Override
    @ResultTransaction
    public Result<UUID> takeRole(UUID userId, String role, Caller operator) {
        return role(role).flatMap(found -> userRoles.findByUserIdAndRoleId(userId, found.getId())
                .map(assignment -> deleteUserRole.execute(assignment.getId(), operator).withData(userId))
                .orElseGet(() -> Result.notFound("The user does not have the role " + role)));
    }

    @Override
    @ResultTransaction
    public Result<UUID> grant(String role, String permission, @Nullable PermissionEffectEnum effect,
                              @Nullable String conditions, @Nullable OffsetDateTime expiresAt, Caller operator) {
        PermissionEffectEnum decided = effect == null ? PermissionEffectEnum.ALLOW : effect;
        return role(role).flatMap(found -> permission(permission).flatMap(allowed ->
                createRolePermission.execute(new CreateRolePermissionDTO(
                                found.getId(), allowed.getId(), decided, conditions, expiresAt), operator)
                        .withData(found.getId())));
    }

    @Override
    @ResultTransaction
    public Result<UUID> revoke(String role, String permission, Caller operator) {
        return role(role).flatMap(found -> permission(permission).flatMap(allowed ->
                rolePermissions.findByRoleIdAndPermissionId(found.getId(), allowed.getId())
                        .map(grant -> deleteRolePermission.execute(grant.getId(), operator).withData(found.getId()))
                        .orElseGet(() -> Result.notFound("The role " + role + " says nothing about " + permission))));
    }

    private Result<RoleEntity> role(String slug) {
        return roles.findBySlug(slug).map(Result::ok)
                .orElseGet(() -> Result.notFound("There is no role " + slug));
    }

    private Result<PermissionEntity> permission(String slug) {
        return permissions.findBySlug(slug).map(Result::ok)
                .orElseGet(() -> Result.notFound("There is no permission " + slug));
    }
}
