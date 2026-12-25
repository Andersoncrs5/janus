package org.janus.shared.infrastructure.persistence;

import io.quarkus.test.junit.QuarkusTest;
import org.janus.modules.authorization.domain.entity.PermissionEntity;
import org.janus.modules.authorization.domain.entity.RoleEntity;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.shared.domain.exception.DataIntegrityViolationException;
import org.janus.support.BaseTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.TestFactory;

import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Supplier;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

@QuarkusTest
@Tag("integration")
@DisplayName("Unique values and soft delete")
class SoftDeleteUniquenessTest extends BaseTest {

    /**
     * @param first  creates a record and returns its id
     * @param again  creates another record that differs from the first only outside the unique value
     * @param delete soft deletes a record
     */
    private record Case(String constraint, Supplier<UUID> first, Consumer<UUID> again, Consumer<UUID> delete) {
    }

    private Stream<Case> cases() {
        String key = UUID.randomUUID().toString();
        UserEntity owner = initUser();
        RoleEntity role = initRole();
        return Stream.of(
                new Case("uk_users_active_email",
                        () -> insertUser(key + "@janus.org", "first" + key),
                        id -> insertUser(key + "@janus.org", "second" + key),
                        userRepository::deleteById),
                new Case("uk_users_active_username",
                        () -> insertUser("first" + key + "@janus.org", key),
                        id -> insertUser("second" + key + "@janus.org", key),
                        userRepository::deleteById),
                new Case("uk_roles_name_active",
                        () -> insertRole("role " + key, "first-" + key),
                        id -> insertRole("role " + key, "second-" + key),
                        roleRepository::deleteById),
                new Case("uk_roles_slug_active",
                        () -> insertRole("first role " + key, "role-" + key),
                        id -> insertRole("second role " + key, "role-" + key),
                        roleRepository::deleteById),
                new Case("uk_permissions_name_active",
                        () -> insertPermission("permission " + key, "first:" + key),
                        id -> insertPermission("permission " + key, "second:" + key),
                        permissionRepository::deleteById),
                new Case("uk_permissions_slug_active",
                        () -> insertPermission("first permission " + key, "slug:" + key),
                        id -> insertPermission("second permission " + key, "slug:" + key),
                        permissionRepository::deleteById),
                new Case("uk_user_roles_active",
                        () -> initUserRole(owner.getId(), role.getId(), null).getId(),
                        id -> initUserRole(owner.getId(), role.getId(), null),
                        userRoleRepository::deleteById),
                new Case("uk_user_credentials_active",
                        () -> userCredentialRepository.insert(createSampleCredentials(owner.getId())).getId(),
                        id -> userCredentialRepository.insert(createSampleCredentials(owner.getId())),
                        userCredentialRepository::deleteById));
    }

    private UUID insertUser(String email, String username) {
        UserEntity user = createSampleUser();
        user.setEmail(email);
        user.setUsername(username);
        return userRepository.insert(user).getId();
    }

    private UUID insertRole(String name, String slug) {
        RoleEntity role = createSampleRole(name, slug);
        role.setSlug(slug);
        return roleRepository.insert(role).getId();
    }

    private UUID insertPermission(String name, String slug) {
        PermissionEntity permission = createSamplePermissionEntity(null);
        permission.setName(name);
        permission.setSlug(slug);
        return permissionRepository.insert(permission).getId();
    }

    @TestFactory
    @DisplayName("a value is unique among existing records and free again once its record is deleted")
    Stream<DynamicTest> uniqueUntilDeleted() {
        return cases().map(each -> DynamicTest.dynamicTest(each.constraint(), () -> {
            UUID first = each.first().get();

            var duplicate = catchThrowableOfType(DataIntegrityViolationException.class, () -> each.again().accept(first));
            assertThat(duplicate).isNotNull();
            assertThat(duplicate.getConstraint()).contains(each.constraint());

            each.delete().accept(first);
            assertThatCode(() -> each.again().accept(first)).doesNotThrowAnyException();
        }));
    }
}
