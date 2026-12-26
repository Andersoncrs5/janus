package org.janus.modules.authorization.application.service.access;

import org.janus.modules.authorization.domain.access.Grant;
import org.janus.modules.authorization.domain.access.UserAccess;
import org.janus.modules.authorization.domain.entity.PermissionEntity;
import org.janus.modules.authorization.domain.entity.RoleEntity;
import org.janus.modules.authorization.port.in.access.IResolveUserAccessUseCase;
import org.janus.modules.authorization.port.out.AccessRepository;
import org.janus.shared.domain.enums.permission.PermissionEffectEnum;
import org.janus.shared.domain.result.Result;
import org.janus.shared.domain.security.Caller;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("PrivilegeGuard")
class PrivilegeGuardTest {

    private static final UUID OPERATOR = UUID.randomUUID();
    private static final PermissionEntity PERMISSION = PermissionEntity.builder().slug("users:delete").build();

    @Mock
    IResolveUserAccessUseCase resolveUserAccess;

    @Mock
    AccessRepository repository;

    @InjectMocks
    PrivilegeGuard guard;

    private static RoleEntity role(String slug) {
        return RoleEntity.builder().id(UUID.randomUUID()).slug(slug).build();
    }

    private void givenOperator(String role, String... permissions) {
        when(resolveUserAccess.execute(OPERATOR)).thenReturn(access(role, permissions));
    }

    private static UserAccess access(String role, String... permissions) {
        return new UserAccess(Set.of(role), Arrays.stream(permissions)
                .filter(permission -> !permission.isEmpty())
                .map(permission -> new Grant(role, permission, PermissionEffectEnum.ALLOW, null))
                .toList());
    }

    private static void assertForbidden(Result<Void> result, String message) {
        assertThat(result.getStatus()).isEqualTo(403);
        assertThat(result.getError()).isEqualTo(message);
    }

    /**
     * What the request of an operator may do, whoever the operator is.
     */
    private static Caller request(String role, String... permissions) {
        return Caller.builder().userId(OPERATOR).roles(Set.of(role)).permissions(Set.of(permissions)).build();
    }

    @Test
    @DisplayName("keeps the master role out of reach of everybody")
    void masterRole() {
        RoleEntity role = role("master");
        Caller master = request("master");

        assertForbidden(guard.checkAssignment(role, master), "The master role is assigned only by the configuration");
        assertForbidden(guard.checkRevocation(role, master), "The master role cannot be revoked");
        assertForbidden(guard.checkGrant(role, PERMISSION, master), "The permissions of the master role cannot be changed");
        verifyNoInteractions(repository);
    }

    @Test
    @DisplayName("lets a master do everything else without comparing permissions")
    void master() {
        Caller master = request("master");

        assertThat(guard.checkAssignment(role("admin"), master).isSuccess()).isTrue();
        assertThat(guard.checkAssignment(role("support"), master).isSuccess()).isTrue();
        assertThat(guard.checkRevocation(role("admin"), master).isSuccess()).isTrue();
        assertThat(guard.checkGrant(role("admin"), PERMISSION, master).isSuccess()).isTrue();
        verifyNoInteractions(repository);
    }

    @Test
    @DisplayName("lets nobody but a master assign or revoke the admin role")
    void adminRole() {
        Caller admin = request("admin", "users:delete");

        assertForbidden(guard.checkAssignment(role("admin"), admin), "Only a master can assign the admin role");
        assertForbidden(guard.checkRevocation(role("admin"), admin), "Only a master can revoke the admin role");
        verifyNoInteractions(repository);
    }

    @Test
    @DisplayName("lets an operator give or take several roles only when each of them is fine")
    void severalRoles() {
        RoleEntity support = role("support");
        RoleEntity administrator = role("admin");
        Caller operator = request("support");
        when(repository.findPermissionsOfRole(support.getId())).thenReturn(Set.of());

        assertThat(guard.checkAssignments(List.of(), operator).isSuccess()).isTrue();
        assertThat(guard.checkAssignments(List.of(support), operator).isSuccess()).isTrue();
        assertThat(guard.checkRevocations(List.of(support), operator).isSuccess()).isTrue();
        assertForbidden(guard.checkAssignments(List.of(support, administrator), operator),
                "Only a master can assign the admin role");
        assertForbidden(guard.checkRevocations(List.of(support, administrator), operator),
                "Only a master can revoke the admin role");
    }

    @Test
    @DisplayName("lists what the operator lacks to assign a role")
    void assignment() {
        RoleEntity support = role("support");
        Caller admin = request("admin", "users:read", "users:update");
        when(repository.findPermissionsOfRole(support.getId()))
                .thenReturn(Set.of("users:read"))
                .thenReturn(Set.of("users:read", "users:delete", "audit:read"));

        assertThat(guard.checkAssignment(support, admin).isSuccess()).isTrue();
        assertForbidden(guard.checkAssignment(support, admin),
                "You cannot assign a role with permissions that you do not have: audit:read, users:delete");
        verify(repository, times(2)).findPermissionsOfRole(support.getId());
    }

    @Test
    @DisplayName("lets an operator revoke a common role whatever it gives")
    void revocation() {
        assertThat(guard.checkRevocation(role("support"), request("admin")).isSuccess()).isTrue();
        verifyNoInteractions(repository);
    }

    @Test
    @DisplayName("lets an operator manage only the permissions they have")
    void grant() {
        assertThat(guard.checkGrant(role("support"), PERMISSION, request("admin", "users:delete")).isSuccess()).isTrue();
        assertForbidden(guard.checkGrant(role("support"), PERMISSION, request("admin", "users:read")),
                "You cannot manage a permission that you do not have: users:delete");
    }

    @Test
    @DisplayName("gives nothing away that the request may not do itself, even when its user may")
    void limitedRequest() {
        RoleEntity support = role("support");
        when(repository.findPermissionsOfRole(support.getId())).thenReturn(Set.of("users:delete"));
        Caller limited = Caller.builder().userId(OPERATOR).permissions(Set.of("user-roles:create")).build();

        assertThat(guard.checkAssignment(support, limited).getStatus()).isEqualTo(403);
        assertThat(guard.checkAssignment(role("admin"), limited).getStatus()).isEqualTo(403);
        assertThat(guard.checkRevocation(role("admin"), limited).getStatus()).isEqualTo(403);
        assertThat(guard.checkGrant(support, PERMISSION, limited).getStatus()).isEqualTo(403);
        verifyNoInteractions(resolveUserAccess);
    }

    @Test
    @DisplayName("lets everybody act on themselves")
    void themselves() {
        assertThat(guard.checkUser(OPERATOR, request("support")).isSuccess()).isTrue();
        verifyNoInteractions(resolveUserAccess);
    }

    @ParameterizedTest
    @CsvSource(nullValues = "-", value = {
            "admin,   users:read users:update, support, users:read, -",
            "admin,   users:read,              support, '',         -",
            "support, users:read,              support, users:read users:delete audit:read, 'You cannot do this to a user who can do more than you: audit:read, users:delete'",
            "support, users:read,              admin,   users:read, Only a master can do this to an administrator",
            "admin,   users:read,              admin,   users:read, Only a master can do this to an administrator",
            "admin,   users:read,              master,  '',         Only a master can do this to an administrator",
            "master,  '',                      admin,   users:read, -",
            "master,  '',                      master,  users:read, -",
    })
    @DisplayName("keeps an operator from acting on somebody who can do more than them")
    void users(String operatorRole, String operatorPermissions, String userRole, String userPermissions, String error) {
        UUID user = UUID.randomUUID();
        lenient().when(resolveUserAccess.execute(user)).thenReturn(access(userRole, userPermissions.split(" ")));
        givenOperator(operatorRole, operatorPermissions.split(" "));

        Result<Void> result = guard.checkUser(user, Caller.builder().userId(OPERATOR).build());

        if (error == null) {
            assertThat(result.isSuccess()).isTrue();
        } else {
            assertForbidden(result, error);
        }
    }

    @ParameterizedTest
    @CsvSource(nullValues = "-", value = {
            "support, users:read,             -",
            "support, users:read audit:read,  You cannot do this to a user who can do more than you: audit:read",
            "admin,   '',                     Only a master can do this to an administrator",
    })
    @DisplayName("keeps an application from acting on somebody who can do more than it")
    void application(String userRole, String userPermissions, String error) {
        UUID user = UUID.randomUUID();
        when(resolveUserAccess.execute(user)).thenReturn(access(userRole, userPermissions.split(" ")));
        Caller application = Caller.builder()
                .type(Caller.Type.APPLICATION)
                .applicationId(UUID.randomUUID())
                .permissions(Set.of("users:read"))
                .build();

        assertThat(guard.checkUser(user, application)).returns(error, Result::getError);

        verifyNoMoreInteractions(resolveUserAccess);
    }

    @Nested
    @DisplayName("for another system that looks after the users")
    class OtherSystems {

        private static final String MORE = "You cannot do this to a user who can do more than you: audit:read";
        private static final String ADMINISTRATOR = "Only a master can do this to an administrator";

        private final UUID user = UUID.randomUUID();
        private final Caller system = Caller.builder().userId(OPERATOR).build();

        @ParameterizedTest
        @CsvSource(nullValues = "-", value = {
                "support, users:read, support, users:read,            -,             -",
                "support, users:read, support, users:read audit:read, " + MORE + ", -",
                "support, users:read, admin,   users:read, " + ADMINISTRATOR + ", " + ADMINISTRATOR,
                "admin,   users:read, master,  '', " + ADMINISTRATOR + ", " + ADMINISTRATOR,
                "master,  '',         admin,   audit:read,            -,             -",
        })
        @DisplayName("compares with what the user has outside of its groups, and only administrators are safe from a "
                + "lockout")
        void limits(String ownerRole, String ownerPermissions, String userRole, String userPermissions,
                    String change, String lockout) {
            givenOperator(ownerRole, ownerPermissions.split(" "));
            lenient().when(resolveUserAccess.withoutProvisionedGroups(user))
                    .thenReturn(access(userRole, userPermissions.split(" ")));

            assertThat(guard.checkProvisioning(user, system)).returns(change, Result::getError);
            assertThat(guard.checkLockout(user, system)).returns(lockout, Result::getError);

            verify(resolveUserAccess, never()).execute(user);
        }

        @Test
        @DisplayName("keeps it away from the account behind its key, even when that one is a master")
        void itself() {
            assertForbidden(guard.checkProvisioning(OPERATOR, system),
                    "A system cannot do this to the account whose key it uses");
            assertForbidden(guard.checkLockout(OPERATOR, system),
                    "A system cannot do this to the account whose key it uses");
            verifyNoInteractions(resolveUserAccess);
        }

        @Test
        @DisplayName("takes an application for what it is, with nobody behind it")
        void application() {
            Caller application = Caller.builder().type(Caller.Type.APPLICATION).applicationId(UUID.randomUUID())
                    .permissions(Set.of("users:read")).build();
            when(resolveUserAccess.withoutProvisionedGroups(user)).thenReturn(access("support", "audit:read"));

            assertForbidden(guard.checkProvisioning(user, application), MORE);
            assertThat(guard.checkLockout(user, application).isSuccess()).isTrue();
        }
    }
}
