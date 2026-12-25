package org.janus.modules.authorization.adapter.in.messaging;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.janus.modules.authorization.application.dto.permission.CreatePermissionDTO;
import org.janus.modules.authorization.application.dto.role.CreateRoleDTO;
import org.janus.modules.authorization.domain.entity.PermissionEntity;
import org.janus.modules.authorization.domain.entity.RoleEntity;
import org.janus.modules.authorization.port.in.access.IManageAccessBySlugUseCase;
import org.janus.modules.authorization.port.in.permission.ICreatePermissionUseCase;
import org.janus.modules.authorization.port.in.role.ICreateRoleUseCase;
import org.janus.shared.domain.command.CommandHandler;
import org.janus.shared.domain.command.Commands;
import org.janus.shared.domain.enums.permission.PermissionEffectEnum;
import org.janus.shared.domain.validations.JsonObjectText;
import org.janus.shared.domain.validations.SingleLine;
import org.janus.shared.domain.validations.WithinYears;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

/**
 * What applications ask for about roles and permissions in messages.
 */
@ApplicationScoped
@RequiredArgsConstructor
public class AccessCommands implements Commands {

    private final ICreateRoleUseCase createRole;
    private final ICreatePermissionUseCase createPermission;
    private final IManageAccessBySlugUseCase access;

    record NewUserRole(
            @NotNull UUID userId,
            @NotBlank @Size(max = 150) @SingleLine String role,
            @Future @WithinYears(100) OffsetDateTime expiresAt
    ) {
    }

    record OldUserRole(@NotNull UUID userId, @NotBlank @Size(max = 150) @SingleLine String role) {
    }

    /**
     * @param effect     {@code null} means that the role allows it
     * @param conditions as in the API, a text with JSON
     */
    record NewRolePermission(
            @NotBlank @Size(max = 150) @SingleLine String role,
            @NotBlank @Size(max = 150) @SingleLine String permission,
            PermissionEffectEnum effect,
            @Size(max = 10_000) @JsonObjectText String conditions,
            @Future @WithinYears(100) OffsetDateTime expiresAt
    ) {
    }

    record OldRolePermission(
            @NotBlank @Size(max = 150) @SingleLine String role,
            @NotBlank @Size(max = 150) @SingleLine String permission
    ) {
    }

    @Override
    public List<CommandHandler<?>> handlers() {
        return List.of(
                new CommandHandler<>("role.create", "roles:create", CreateRoleDTO.class, (role, _) ->
                        createRole.execute(role).map(RoleEntity::getId)),
                new CommandHandler<>("permission.create", "permissions:create", CreatePermissionDTO.class,
                        (permission, caller) -> createPermission.execute(permission, caller.userId())
                                .map(PermissionEntity::getId)),
                new CommandHandler<>("user-role.create", "user-roles:assign", NewUserRole.class, (it, caller) ->
                        access.giveRole(it.userId(), it.role(), it.expiresAt(), caller)),
                new CommandHandler<>("user-role.delete", "user-roles:revoke", OldUserRole.class, (it, caller) ->
                        access.takeRole(it.userId(), it.role(), caller)),
                new CommandHandler<>("role-permission.create", "role-permissions:assign", NewRolePermission.class,
                        (it, caller) -> access.grant(
                                it.role(), it.permission(), it.effect(), it.conditions(), it.expiresAt(), caller)),
                new CommandHandler<>("role-permission.delete", "role-permissions:revoke", OldRolePermission.class,
                        (it, caller) -> access.revoke(it.role(), it.permission(), caller)));
    }
}
