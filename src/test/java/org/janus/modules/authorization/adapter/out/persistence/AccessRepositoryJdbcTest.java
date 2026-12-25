package org.janus.modules.authorization.adapter.out.persistence;

import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import org.janus.modules.authorization.domain.access.AssignedRole;
import org.janus.modules.authorization.domain.access.Grant;
import org.janus.modules.authorization.domain.access.GrantedPermission;
import org.janus.modules.authorization.domain.entity.GroupEntity;
import org.janus.modules.authorization.domain.entity.PermissionEntity;
import org.janus.modules.authorization.domain.entity.RoleEntity;
import org.janus.modules.authorization.domain.entity.RolePermissionEntity;
import org.janus.modules.authorization.domain.entity.UserRoleEntity;
import org.janus.modules.authorization.port.out.AccessRepository;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.shared.domain.enums.permission.PermissionEffectEnum;
import org.janus.support.BaseTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;

import java.time.OffsetDateTime;
import java.util.UUID;
import java.util.stream.Stream;

import static java.time.temporal.ChronoUnit.MILLIS;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static org.junit.jupiter.api.DynamicTest.dynamicTest;

@QuarkusTest
@Tag("integration")
@DisplayName("AccessRepositoryJdbc")
class AccessRepositoryJdbcTest extends BaseTest {

    @Inject
    AccessRepository repository;

    private record Change(String name, Runnable action) {
    }

    private UserEntity user;
    private RoleEntity role;
    private PermissionEntity permission;
    private UserRoleEntity assignment;
    private RolePermissionEntity grant;

    @BeforeEach
    void setUp() {
        user = initUser();
        role = initRole();
        permission = initPermission(null);
        assignment = initUserRole(user.getId(), role.getId(), OffsetDateTime.now().plusDays(1));
        grant = rolePermissionRepository.insert(RolePermissionEntity.builder()
                .roleId(role.getId())
                .permissionId(permission.getId())
                .effect(PermissionEffectEnum.DENY)
                .conditions("{\"scope\": \"all\"}")
                .expiresAt(OffsetDateTime.now().plusDays(1))
                .build());
    }

    @Test
    @DisplayName("finds the roles and what they grant, with effect and conditions")
    void findsRolesAndGrants() {
        assertThat(repository.findRoles(user.getId())).containsExactly(role.getSlug());
        assertThat(repository.findGrants(user.getId())).singleElement()
                .returns(role.getSlug(), Grant::role)
                .returns(permission.getSlug(), Grant::permission)
                .returns(PermissionEffectEnum.DENY, Grant::effect)
                .returns("{\"scope\": \"all\"}", Grant::conditions);
        assertThat(repository.findRoles(initUser().getId())).isEmpty();
        assertThat(repository.findUsersWith(role.getSlug())).containsExactly(user.getId());
        assertThat(repository.findUsersWith(initRole().getSlug())).isEmpty();
    }

    @Test
    @DisplayName("finds the roles of the groups too, once each, but not of those that are gone")
    void rolesOfGroups() {
        RoleEntity shared = initRoleWith("users:read");
        GroupEntity group = initGroup(shared, user.getId());
        GroupEntity other = initGroup(shared, user.getId());

        assertThat(repository.findRoles(user.getId())).containsExactlyInAnyOrder(role.getSlug(), shared.getSlug());
        assertThat(repository.findGrants(user.getId())).extracting(Grant::permission).contains("users:read");
        assertThat(repository.findUsersWith(shared.getSlug())).containsExactly(user.getId());
        assertThat(repository.findUsersGranted("users:read")).contains(user.getId()).doesNotHaveDuplicates();
        assertThat(repository.findAssignedRoles(user.getId())).as("what somebody gave to the user")
                .extracting(AssignedRole::slug).containsExactly(role.getSlug());

        groupRepository.deleteById(group.getId());
        assertThat(repository.findRoles(user.getId())).contains(shared.getSlug());
        groupRepository.removeMember(other.getId(), user.getId());
        assertThat(repository.findRoles(user.getId())).containsExactly(role.getSlug());
    }

    @Test
    @DisplayName("tells apart what comes from a group of another system")
    void ownRoles() {
        RoleEntity shared = initRoleWith("users:read");
        GroupEntity group = initGroup(shared, user.getId());

        assertThat(repository.findOwnRoles(user.getId())).contains(shared.getSlug());
        assertThat(repository.findOwnGrants(user.getId())).extracting(Grant::permission).contains("users:read");

        group.setIsProvisioned(true);
        groupRepository.save(group);

        assertThat(repository.findRoles(user.getId())).contains(shared.getSlug());
        assertThat(repository.findOwnRoles(user.getId())).containsExactly(role.getSlug());
        assertThat(repository.findOwnGrants(user.getId())).extracting(Grant::permission).doesNotContain("users:read");
    }

    @Test
    @DisplayName("finds who has a permission from a role, whatever another role says")
    void usersGranted() {
        assertThat(repository.findUsersGranted(permission.getSlug())).as("it is denied").isEmpty();

        assertThat(repository.findUsersGranted("users:read")).as("the master may do everything").isNotEmpty()
                .doesNotContain(user.getId()).doesNotHaveDuplicates();
    }

    @Test
    @DisplayName("finds what is assigned, even while the role or the permission is turned off")
    void assignments() {
        role.setIsActive(false);
        roleRepository.save(role);
        permission.setIsActive(false);
        permissionRepository.save(permission);

        assertThat(repository.findAssignedRoles(user.getId())).singleElement()
                .returns(role.getId(), AssignedRole::id)
                .returns(role.getSlug(), AssignedRole::slug)
                .satisfies(it -> assertThat(it.expiresAt()).isCloseTo(assignment.getExpiresAt(), within(1, MILLIS)));
        assertThat(repository.findGrantedPermissions(role.getId())).singleElement()
                .returns(permission.getId(), GrantedPermission::id)
                .returns(permission.getSlug(), GrantedPermission::slug)
                .returns(PermissionEffectEnum.DENY, GrantedPermission::effect)
                .returns("{\"scope\": \"all\"}", GrantedPermission::conditions)
                .satisfies(it -> assertThat(it.expiresAt()).isCloseTo(grant.getExpiresAt(), within(1, MILLIS)));

        userRoleRepository.deleteById(assignment.getId());
        rolePermissionRepository.deleteById(grant.getId());

        assertThat(repository.findAssignedRoles(user.getId())).isEmpty();
        assertThat(repository.findGrantedPermissions(role.getId())).isEmpty();
    }

    private static UUID justBefore(UUID id) {
        return new UUID(id.getMostSignificantBits(), id.getLeastSignificantBits() - 1);
    }

    @Test
    @DisplayName("finds who has roles and which roles allow something, some at a time")
    void linked() {
        initUserRole(user.getId(), initRole().getId(), null);

        assertThat(repository.findUsersWithRoles(justBefore(user.getId()), 1)).containsExactly(user.getId());
        assertThat(repository.findRolesWithPermissions(justBefore(role.getId()), 1)).containsExactly(role.getId());
        assertThat(repository.findUsersWithRoles(user.getId(), 5)).doesNotContain(user.getId()).hasSizeLessThan(6);
        assertThat(repository.findRolesWithPermissions(null, 1)).hasSize(1);

        userRoleRepository.deleteById(assignment.getId());
        rolePermissionRepository.deleteById(grant.getId());

        assertThat(repository.findUsersWithRoles(justBefore(user.getId()), 1)).containsExactly(user.getId());
        assertThat(repository.findRolesWithPermissions(justBefore(role.getId()), 1)).doesNotContain(role.getId());
    }

    @Test
    @DisplayName("finds one link by both of its ends")
    void links() {
        assertThat(userRoleRepository.findByUserIdAndRoleId(user.getId(), role.getId()))
                .get().returns(assignment.getId(), UserRoleEntity::getId);
        assertThat(rolePermissionRepository.findByRoleIdAndPermissionId(role.getId(), permission.getId()))
                .get().returns(grant.getId(), RolePermissionEntity::getId);
        assertThat(permissionRepository.findBySlug(permission.getSlug()))
                .get().returns(permission.getId(), PermissionEntity::getId);

        userRoleRepository.deleteById(assignment.getId());
        rolePermissionRepository.deleteById(grant.getId());

        assertThat(userRoleRepository.findByUserIdAndRoleId(user.getId(), role.getId())).isEmpty();
        assertThat(rolePermissionRepository.findByRoleIdAndPermissionId(role.getId(), permission.getId())).isEmpty();
        assertThat(permissionRepository.findBySlug("no:such:permission")).isEmpty();
    }

    @Test
    @DisplayName("finds what a role allows, not what it denies or no longer grants")
    void permissionsOfRole() {
        PermissionEntity allowed = initPermission(null);
        PermissionEntity expired = initPermission(null);
        rolePermissionRepository.insert(RolePermissionEntity.builder()
                .roleId(role.getId()).permissionId(allowed.getId()).build());
        rolePermissionRepository.insert(RolePermissionEntity.builder()
                .roleId(role.getId()).permissionId(expired.getId())
                .expiresAt(OffsetDateTime.now().plusDays(1)).build());
        assertThat(repository.findPermissionsOfRole(role.getId()))
                .containsExactlyInAnyOrder(allowed.getSlug(), expired.getSlug());

        permissionRepository.deleteById(expired.getId());

        assertThat(repository.findPermissionsOfRole(role.getId())).containsExactly(allowed.getSlug());
    }

    @TestFactory
    @DisplayName("ignores what is no longer in force")
    Stream<DynamicTest> ignoresWhatIsNotInForce() {
        OffsetDateTime past = OffsetDateTime.now().minusMinutes(1);
        return Stream.of(
                new Change("expired assignment", () -> {
                    assignment.setExpiresAt(past);
                    userRoleRepository.save(assignment);
                }),
                new Change("revoked assignment", () -> userRoleRepository.deleteById(assignment.getId())),
                new Change("inactive role", () -> {
                    role.setIsActive(false);
                    roleRepository.save(role);
                }),
                new Change("deleted role", () -> roleRepository.deleteById(role.getId()))
        ).map(each -> dynamicTest(each.name(), () -> {
            setUp();
            each.action().run();

            assertThat(repository.findRoles(user.getId())).isEmpty();
            assertThat(repository.findGrants(user.getId())).isEmpty();
            assertThat(repository.findUsersWith(role.getSlug())).isEmpty();
        }));
    }

    @TestFactory
    @DisplayName("keeps the role but ignores a grant that is no longer in force")
    Stream<DynamicTest> ignoresGrantsNotInForce() {
        return Stream.of(
                new Change("revoked grant", () -> rolePermissionRepository.deleteById(grant.getId())),
                new Change("inactive permission", () -> {
                    permission.setIsActive(false);
                    permissionRepository.save(permission);
                }),
                new Change("deleted permission", () -> permissionRepository.deleteById(permission.getId()))
        ).map(each -> dynamicTest(each.name(), () -> {
            setUp();
            each.action().run();

            assertThat(repository.findRoles(user.getId())).containsExactly(role.getSlug());
            assertThat(repository.findGrants(user.getId())).isEmpty();
        }));
    }
}
