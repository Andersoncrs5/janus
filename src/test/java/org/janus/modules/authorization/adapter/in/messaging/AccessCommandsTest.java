package org.janus.modules.authorization.adapter.in.messaging;

import org.janus.modules.authorization.application.dto.permission.CreatePermissionDTO;
import org.janus.modules.authorization.application.dto.role.CreateRoleDTO;
import org.janus.modules.authorization.domain.entity.PermissionEntity;
import org.janus.modules.authorization.domain.entity.RoleEntity;
import org.janus.modules.authorization.port.in.access.IManageAccessBySlugUseCase;
import org.janus.modules.authorization.port.in.permission.ICreatePermissionUseCase;
import org.janus.modules.authorization.port.in.role.ICreateRoleUseCase;
import org.janus.shared.domain.command.CommandHandler;
import org.janus.shared.domain.enums.permission.PermissionEffectEnum;
import org.janus.shared.domain.result.Result;
import org.janus.shared.domain.security.Caller;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.OffsetDateTime;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("Commands about roles and permissions")
class AccessCommandsTest {

    private static final Caller SHOP =
            Caller.builder().type(Caller.Type.APPLICATION).applicationId(UUID.randomUUID()).build();
    private static final UUID USER = UUID.randomUUID();
    private static final UUID ROLE = UUID.randomUUID();
    private static final UUID PERMISSION = UUID.randomUUID();
    private static final OffsetDateTime TOMORROW = OffsetDateTime.now().plusDays(1);

    @Mock
    ICreateRoleUseCase createRole;

    @Mock
    ICreatePermissionUseCase createPermission;

    @Mock
    IManageAccessBySlugUseCase access;

    @InjectMocks
    AccessCommands commands;

    private Result<UUID> run(String type, Object data) {
        return commands.handlers().stream()
                .filter(handler -> handler.type().equals(type))
                .findFirst().orElseThrow()
                .handle(data, SHOP);
    }

    @Test
    @DisplayName("need the same permissions as in the API")
    void permissions() {
        assertThat(commands.handlers()).extracting(CommandHandler::type, CommandHandler::permission)
                .containsExactlyInAnyOrder(
                        tuple("role.create", "roles:create"),
                        tuple("permission.create", "permissions:create"),
                        tuple("user-role.create", "user-roles:assign"),
                        tuple("user-role.delete", "user-roles:revoke"),
                        tuple("role-permission.create", "role-permissions:assign"),
                        tuple("role-permission.delete", "role-permissions:revoke"));
    }

    @Test
    @DisplayName("create the roles and the permissions of an application")
    void create() {
        CreateRoleDTO role = new CreateRoleDTO("Cashier", "Sells", "cashier");
        CreatePermissionDTO permission = new CreatePermissionDTO(
                "Refund", "sales:refund", null, "shop", "sale", "refund", null, null, null);
        when(createRole.execute(role)).thenReturn(Result.created(RoleEntity.builder().id(ROLE).build()));
        when(createPermission.execute(permission, null))
                .thenReturn(Result.created(PermissionEntity.builder().id(PERMISSION).build()));

        assertThat(run("role.create", role).getData()).isEqualTo(ROLE);
        assertThat(run("permission.create", permission).getData()).isEqualTo(PERMISSION);
    }

    @Test
    @DisplayName("name roles and permissions by their slugs, which an application knows")
    void link() {
        when(access.giveRole(USER, "cashier", TOMORROW, SHOP)).thenReturn(Result.ok(USER));
        when(access.takeRole(USER, "cashier", SHOP)).thenReturn(Result.ok(USER));
        when(access.grant("cashier", "sales:refund", PermissionEffectEnum.ALLOW, null, TOMORROW, SHOP))
                .thenReturn(Result.ok(ROLE));
        when(access.revoke("cashier", "sales:refund", SHOP)).thenReturn(Result.ok(ROLE));

        assertThat(run("user-role.create", new AccessCommands.NewUserRole(USER, "cashier", TOMORROW)).getData())
                .isEqualTo(USER);
        assertThat(run("user-role.delete", new AccessCommands.OldUserRole(USER, "cashier")).getData())
                .isEqualTo(USER);
        assertThat(run("role-permission.create", new AccessCommands.NewRolePermission(
                "cashier", "sales:refund", PermissionEffectEnum.ALLOW, null, TOMORROW)).getData()).isEqualTo(ROLE);
        assertThat(run("role-permission.delete", new AccessCommands.OldRolePermission("cashier", "sales:refund"))
                .getData()).isEqualTo(ROLE);
    }
}
