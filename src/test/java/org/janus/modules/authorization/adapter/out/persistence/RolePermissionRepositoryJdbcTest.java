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
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@QuarkusTest
public class RolePermissionRepositoryJdbcTest extends BaseTest {

    @Inject
    RolePermissionRepository repository;

    @Nested
    class Create {

        @Test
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
    class FindByRoleIdAndPermissionId {

        @Test
        void successWhenExists() {
            UserEntity user = initUser();
            RoleEntity role = initRole();
            PermissionEntity permission = initPermission(user.getId());
            RolePermissionEntity created = repository.save(createRolePermissionEntity(role.getId(), permission.getId(), user.getId()));

            Optional<RolePermissionEntity> result = repository.findByRoleIdAndPermissionId(role.getId(), permission.getId());

            assertThat(result.isPresent()).isTrue();
            assertThat(result.get().getId()).isEqualTo(created.getId());
        }

        @Test
        void emptyWhenNotFound() {
            Optional<RolePermissionEntity> result = repository.findByRoleIdAndPermissionId(UUID.randomUUID(), UUID.randomUUID());

            assertThat(result.isEmpty()).isTrue();
        }
    }

    @Nested
    class FindAllByRoleId {

        @Test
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
    class FindAllByPermissionId {

        @Test
        void success() {
            UserEntity user = initUser();
            RoleEntity role1 = initRole();
            RoleEntity role2 = initRole();
            PermissionEntity perm = initPermission(user.getId());

            repository.save(createRolePermissionEntity(role1.getId(), perm.getId(), user.getId()));
            repository.save(createRolePermissionEntity(role2.getId(), perm.getId(), user.getId()));

            List<RolePermissionEntity> results = repository.findAllByPermissionId(perm.getId());

            assertThat(results.size()).isEqualTo(2);
        }
    }

    @Nested
    class ExistsByRoleIdAndPermissionId {

        @Test
        void returnsTrueWhenExists() {
            UserEntity user = initUser();
            RoleEntity role = initRole();
            PermissionEntity permission = initPermission(user.getId());
            repository.save(createRolePermissionEntity(role.getId(), permission.getId(), user.getId()));

            boolean exists = repository.existsByRoleIdAndPermissionId(role.getId(), permission.getId());

            assertThat(exists).isTrue();
        }

        @Test
        void returnsFalseWhenDoesNotExist() {
            boolean exists = repository.existsByRoleIdAndPermissionId(UUID.randomUUID(), UUID.randomUUID());

            assertThat(exists).isFalse();
        }
    }

    @Nested
    class CountByRoleId {

        @Test
        void success() {
            UserEntity user = initUser();
            RoleEntity role = initRole();
            PermissionEntity perm1 = initPermission(user.getId());
            PermissionEntity perm2 = initPermission(user.getId());

            repository.save(createRolePermissionEntity(role.getId(), perm1.getId(), user.getId()));
            repository.save(createRolePermissionEntity(role.getId(), perm2.getId(), user.getId()));

            long count = repository.countByRoleId(role.getId());

            assertThat(count).isEqualTo(2);
        }
    }

    @Nested
    class FindAll {

        @Test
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
    class Update {

        @Test
        void successWithOptimisticLock() {
            UserEntity user = initUser();
            RoleEntity role = initRole();
            PermissionEntity permission = initPermission(user.getId());

            RolePermissionEntity entity = repository.save(createRolePermissionEntity(role.getId(), permission.getId(), user.getId()));

            entity.setEffect(PermissionEffectEnum.DENY);
            RolePermissionEntity updated = repository.save(entity);

            assertThat(updated.getEffect()).isEqualTo(PermissionEffectEnum.DENY);

        }

        @Test
        void throwsExceptionOnVersionMismatch() {
            UserEntity user = initUser();
            RoleEntity role = initRole();
            PermissionEntity permission = initPermission(user.getId());

            RolePermissionEntity entity = repository.save(createRolePermissionEntity(role.getId(), permission.getId(), user.getId()));

            entity.setVersion(99L);

            assertThatThrownBy(() -> repository.save(entity)).isInstanceOf(OptimisticLockException.class);
        }
    }
}
