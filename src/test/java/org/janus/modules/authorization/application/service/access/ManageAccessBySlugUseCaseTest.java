package org.janus.modules.authorization.application.service.access;

import org.janus.modules.authorization.application.dto.rolepermission.CreateRolePermissionDTO;
import org.janus.modules.authorization.application.dto.userrole.CreateUserRoleDTO;
import org.janus.modules.authorization.domain.entity.PermissionEntity;
import org.janus.modules.authorization.domain.entity.RoleEntity;
import org.janus.modules.authorization.domain.entity.RolePermissionEntity;
import org.janus.modules.authorization.domain.entity.UserRoleEntity;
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
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("ManageAccessBySlugUseCase")
class ManageAccessBySlugUseCaseTest {

    private static final Caller OPERATOR = Caller.builder().userId(UUID.randomUUID()).build();
    private static final UUID USER = UUID.randomUUID();
    private static final RoleEntity ROLE = RoleEntity.builder().id(UUID.randomUUID()).slug("cashier").build();
    private static final PermissionEntity PERMISSION =
            PermissionEntity.builder().id(UUID.randomUUID()).slug("sales:refund").build();
    private static final OffsetDateTime TOMORROW = OffsetDateTime.now().plusDays(1);

    @Mock
    RoleRepository roles;
    @Mock
    PermissionRepository permissions;
    @Mock
    UserRoleRepository userRoles;
    @Mock
    RolePermissionRepository rolePermissions;
    @Mock
    ICreateUserRoleUseCase createUserRole;
    @Mock
    IDeleteUserRoleByIdUseCase deleteUserRole;
    @Mock
    ICreateRolePermissionUseCase createRolePermission;
    @Mock
    IDeleteRolePermissionByIdUseCase deleteRolePermission;
    @InjectMocks
    ManageAccessBySlugUseCase useCase;

    private void roleExists() {
        when(roles.findBySlug("cashier")).thenReturn(Optional.of(ROLE));
    }

    private void permissionExists() {
        when(permissions.findBySlug("sales:refund")).thenReturn(Optional.of(PERMISSION));
    }

    @Test
    @DisplayName("gives a role to a user with the rules of the API")
    void givesRole() {
        roleExists();
        when(createUserRole.execute(new CreateUserRoleDTO(USER, ROLE.getId(), TOMORROW), OPERATOR))
                .thenReturn(Result.created(UserRoleEntity.builder().build()));

        assertThat(useCase.giveRole(USER, "cashier", TOMORROW, OPERATOR).getData()).isEqualTo(USER);
    }

    @Test
    @DisplayName("takes a role from a user with the rules of the API")
    void takesRole() {
        UserRoleEntity assignment = UserRoleEntity.builder().id(UUID.randomUUID()).build();
        roleExists();
        when(userRoles.findByUserIdAndRoleId(USER, ROLE.getId())).thenReturn(Optional.of(assignment));
        when(deleteUserRole.execute(assignment.getId(), OPERATOR)).thenReturn(Result.ok());

        assertThat(useCase.takeRole(USER, "cashier", OPERATOR).getData()).isEqualTo(USER);
    }

    @Test
    @DisplayName("lets a role do something, which it is allowed to unless somebody says otherwise")
    void grants() {
        roleExists();
        permissionExists();
        when(createRolePermission.execute(new CreateRolePermissionDTO(ROLE.getId(), PERMISSION.getId(),
                PermissionEffectEnum.ALLOW, null, TOMORROW), OPERATOR))
                .thenReturn(Result.created(RolePermissionEntity.builder().build()));

        assertThat(useCase.grant("cashier", "sales:refund", null, null, TOMORROW, OPERATOR).getData())
                .isEqualTo(ROLE.getId());
    }

    @Test
    @DisplayName("does not let a role do something anymore")
    void revokes() {
        RolePermissionEntity grant = RolePermissionEntity.builder().id(UUID.randomUUID()).build();
        roleExists();
        permissionExists();
        when(rolePermissions.findByRoleIdAndPermissionId(ROLE.getId(), PERMISSION.getId()))
                .thenReturn(Optional.of(grant));
        when(deleteRolePermission.execute(grant.getId(), OPERATOR)).thenReturn(Result.ok());

        assertThat(useCase.revoke("cashier", "sales:refund", OPERATOR).getData()).isEqualTo(ROLE.getId());
    }

    @Test
    @DisplayName("says which role or permission does not exist")
    void unknown() {
        when(roles.findBySlug("nobody")).thenReturn(Optional.empty());
        roleExists();
        when(permissions.findBySlug("nothing")).thenReturn(Optional.empty());

        assertThat(List.of(
                useCase.giveRole(USER, "nobody", null, OPERATOR),
                useCase.takeRole(USER, "nobody", OPERATOR),
                useCase.grant("nobody", "nothing", null, null, null, OPERATOR),
                useCase.revoke("nobody", "nothing", OPERATOR)))
                .allSatisfy(result -> assertThat(result)
                        .returns(404, Result::getStatus).returns("There is no role nobody", Result::getError));
        assertThat(List.of(
                useCase.grant("cashier", "nothing", null, null, null, OPERATOR),
                useCase.revoke("cashier", "nothing", OPERATOR)))
                .allSatisfy(result -> assertThat(result).returns("There is no permission nothing", Result::getError));
        verifyNoInteractions(createUserRole, deleteUserRole, createRolePermission, deleteRolePermission);
    }

    @Test
    @DisplayName("has nothing to take from who does not have it")
    void nothingToTake() {
        roleExists();
        permissionExists();
        when(userRoles.findByUserIdAndRoleId(USER, ROLE.getId())).thenReturn(Optional.empty());
        when(rolePermissions.findByRoleIdAndPermissionId(ROLE.getId(), PERMISSION.getId()))
                .thenReturn(Optional.empty());

        assertThat(useCase.takeRole(USER, "cashier", OPERATOR).getStatus()).isEqualTo(404);
        assertThat(useCase.revoke("cashier", "sales:refund", OPERATOR).getStatus()).isEqualTo(404);
        verifyNoInteractions(deleteUserRole, deleteRolePermission);
    }
}
