package org.janus.modules.authorization.adapter.out.persistence;

import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import org.janus.modules.authorization.application.dto.rolepermission.RolePermissionFilterDTO;
import org.janus.modules.authorization.domain.entity.PermissionEntity;
import org.janus.modules.authorization.domain.entity.RoleEntity;
import org.janus.modules.authorization.domain.entity.RolePermissionEntity;
import org.janus.modules.authorization.port.out.RolePermissionRepository;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.shared.domain.enums.permission.PermissionEffectEnum;
import org.janus.shared.domain.exception.OptimisticLockException;
import org.janus.shared.domain.page.Page;
import org.janus.support.BaseTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@QuarkusTest
@Tag("integration")
@DisplayName("The permissions of the roles in the database")
public class RolePermissionRepositoryJdbcTest extends BaseTest {

    @Inject
    RolePermissionRepository repository;

    @Nested
    @DisplayName("creates")
    class Create {

        @Test
        @DisplayName("one")
        void success() {
            UserEntity user = initUser();
            RoleEntity role = initRole();
            PermissionEntity permission = initPermission(user.getId());

            RolePermissionEntity rolePermission = createRolePermissionEntity(role.getId(), permission.getId(), user.getId());

            RolePermissionEntity saved = repository.save(rolePermission);

            assertThat(saved.getId()).isNotNull();
            assertThat(saved.getRoleId()).isEqualTo(role.getId());
            assertThat(saved.getPermissionId()).isEqualTo(permission.getId());
            assertThat(saved.getAssignedBy()).isEqualTo(user.getId());
            assertThat(saved.getEffect()).isEqualTo(PermissionEffectEnum.ALLOW);
            assertThat(saved.getCreatedAt()).isNotNull();
            assertThat(saved.getUpdatedAt()).isNotNull();
            assertThat(saved.getVersion()).isEqualTo(0L);
        }
    }

    @Nested
    @DisplayName("finds all of a role")
    class FindAllByRoleId {

        @Test
        @DisplayName("whatever they are")
        void success() {
            UserEntity user = initUser();
            RoleEntity role = initRole();
            PermissionEntity perm1 = initPermission(user.getId());
            PermissionEntity perm2 = initPermission(user.getId());

            repository.save(createRolePermissionEntity(role.getId(), perm1.getId(), user.getId()));
            repository.save(createRolePermissionEntity(role.getId(), perm2.getId(), user.getId()));

            List<RolePermissionEntity> results = repository.findAllByRoleId(role.getId());

            assertThat(results.size()).isEqualTo(2);
        }
    }

    @Nested
    @DisplayName("knows whether a role has a permission")
    class ExistsByRoleIdAndPermissionId {

        @Test
        @DisplayName("and it has")
        void returnsTrueWhenExists() {
            UserEntity user = initUser();
            RoleEntity role = initRole();
            PermissionEntity permission = initPermission(user.getId());
            repository.save(createRolePermissionEntity(role.getId(), permission.getId(), user.getId()));

            boolean exists = repository.existsByRoleIdAndPermissionId(role.getId(), permission.getId());

            assertThat(exists).isTrue();
        }

        @Test
        @DisplayName("and it has not")
        void returnsFalseWhenDoesNotExist() {
            boolean exists = repository.existsByRoleIdAndPermissionId(UUID.randomUUID(), UUID.randomUUID());

            assertThat(exists).isFalse();
        }
    }

    @Nested
    @DisplayName("searches")
    class FindAll {

        @Test
        @DisplayName("with filters and pages")
        void withPaginationAndFilters() {
            UserEntity user = initUser();
            RoleEntity role = initRole();
            PermissionEntity perm = initPermission(user.getId());
            repository.save(createRolePermissionEntity(role.getId(), perm.getId(), user.getId()));

            RolePermissionFilterDTO filter = new RolePermissionFilterDTO();
            filter.setRoleId(role.getId());
            filter.setPage(0);
            filter.setSize(10);

            Page<RolePermissionEntity> page = repository.findAll(filter);

            assertThat(page.getTotalElements()).isEqualTo(1);
            assertThat(page.getContent().size()).isEqualTo(1);
            assertThat(page.getContent().get(0).getRoleId()).isEqualTo(role.getId());
        }
    }

    @Nested
    @DisplayName("updates")
    class Update {

        @Test
        @DisplayName("with the version that is there")
        void successWithOptimisticLock() {
            UserEntity user = initUser();
            RoleEntity role = initRole();
            PermissionEntity permission = initPermission(user.getId());

            RolePermissionEntity entity = repository.save(
                    createRolePermissionEntity(role.getId(), permission.getId(), user.getId()));

            entity.setEffect(PermissionEffectEnum.DENY);
            RolePermissionEntity updated = repository.save(entity);

            assertThat(updated.getEffect()).isEqualTo(PermissionEffectEnum.DENY);
        }

        @Test
        @DisplayName("nothing with an old version")
        void throwsExceptionOnVersionMismatch() {
            UserEntity user = initUser();
            RoleEntity role = initRole();
            PermissionEntity permission = initPermission(user.getId());

            RolePermissionEntity entity = repository.save(
                    createRolePermissionEntity(role.getId(), permission.getId(), user.getId()));

            entity.setVersion(99L);

            assertThatThrownBy(() -> repository.save(entity)).isInstanceOf(OptimisticLockException.class);
        }
    }
}
