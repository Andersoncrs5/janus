package org.janus.modules.authorization.adapter.out.persistence;

import io.quarkus.test.junit.QuarkusTest;
import org.janus.modules.authorization.application.dto.permission.PermissionFilterDTO;
import org.janus.modules.authorization.domain.entity.PermissionEntity;
import org.janus.shared.domain.enums.permission.PermissionRiskLevel;
import org.janus.shared.domain.exception.OptimisticLockException;
import org.janus.shared.domain.page.Page;
import org.janus.support.BaseTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@QuarkusTest
@Tag("integration")
@DisplayName("The permissions in the database")
public class PermissionRepositoryJdbcTest extends BaseTest {

    protected PermissionEntity createSamplePermission(
            String name,
            String slug
    ) {
        String unique = UUID.randomUUID()
                .toString()
                .replace("-", "")
                .toLowerCase();

        return PermissionEntity.builder()
                .id(UUID.randomUUID())
                .name(name)
                .slug(slug + ":" + unique)
                .description("Test Permission Description")
                .module("IDENTITY")
                .resource("USER")
                .action("read-" + unique)
                .riskLevel(PermissionRiskLevel.LOW)
                .isActive(true)
                .isSystem(false)
                .metadata("{\"category\":\"test\"}")
                .createdBy(null)
                .build();
    }

    protected PermissionEntity initPermission(String name, String slug) {
        return permissionRepository.insert(createSamplePermission(name, slug));
    }

    @Nested
    @DisplayName("inserts")
    class Insert {
        @Test
        @DisplayName("with a new id when there is none")
        void shouldInsertPermissionWithGeneratedIdWhenIdIsNull() {
            PermissionEntity permission = createSamplePermission("READ_USERS", "users:read");
            permission.setId(null);
            PermissionEntity saved = permissionRepository.insert(permission);
            assertThat(saved).isNotNull();
            assertThat(saved.getId()).isNotNull();
            assertThat(saved.getVersion()).isEqualTo(0L);
            Optional<PermissionEntity> fetched = permissionRepository.findByName("READ_USERS");
            assertThat(fetched).isPresent();
            assertThat(fetched.get().getSlug()).containsIgnoringCase("users:read");
            assertThat(fetched.get().getModule()).isEqualTo("IDENTITY");
            assertThat(fetched.get().getResource()).isEqualTo("USER");
        }

        @Test
        @DisplayName("with the id that it has")
        void shouldInsertPermissionWithProvidedId() {
            PermissionEntity permission = createSamplePermission("WRITE_USERS", "users:write");
            UUID customId = permission.getId();
            PermissionEntity saved = permissionRepository.insert(permission);
            assertThat(saved.getId()).isEqualTo(customId);
            Optional<PermissionEntity> fetched = permissionRepository.findByName("WRITE_USERS");
            assertThat(fetched).isPresent();
            assertThat(fetched.get().getId()).isEqualTo(customId);
        }
    }

    @Nested
    @DisplayName("saves")
    class Save {
        @Test
        @DisplayName("what is not there yet")
        void shouldInsertWhenPermissionDoesNotExist() {
            PermissionEntity permission = createSamplePermission("DELETE_USERS", "users:delete");
            PermissionEntity result = permissionRepository.save(permission);
            assertThat(result.getId()).isNotNull();
            assertThat(permissionRepository.existsByName("DELETE_USERS")).isTrue();
        }

        @Test
        @DisplayName("what is there already")
        void shouldUpdateWhenPermissionAlreadyExists() {
            PermissionEntity permission = initPermission("UPDATE_USERS", "users:update");
            permission.setDescription("Updated permission description");
            permission.setIsActive(false);
            permission.setRiskLevel(PermissionRiskLevel.HIGH);
            PermissionEntity updated = permissionRepository.save(permission);
            assertThat(updated.getDescription()).isEqualTo("Updated permission description");
            Optional<PermissionEntity> fetched = permissionRepository.findByName("UPDATE_USERS");
            assertThat(fetched).isPresent();
            assertThat(fetched.get().getDescription()).isEqualTo("Updated permission description");
            assertThat(fetched.get().getIsActive()).isFalse();
            assertThat(fetched.get().getRiskLevel()).isEqualTo(PermissionRiskLevel.HIGH);
        }

        @Test
        @DisplayName("nothing with an old version")
        void shouldThrowExceptionWhenOptimisticLockFails() {
            PermissionEntity permission = initPermission("AUDIT_READ", "audit:read");
            permission.setVersion(99L);
            assertThatThrownBy(() -> permissionRepository.save(permission)).isInstanceOf(OptimisticLockException.class);
        }
    }

    @Nested
    @DisplayName("finds one by its name")
    class FindByName {
        @Test
        @DisplayName("that is there")
        void shouldReturnPermissionWhenNameExists() {
            PermissionEntity permission = initPermission("SESSION_READ", "session:read");
            Optional<PermissionEntity> result = permissionRepository.findByName("SESSION_READ");
            assertThat(result).isPresent();
            assertThat(result.get().getId()).isEqualTo(permission.getId());
            assertThat(result.get().getSlug()).containsIgnoringCase("session:read");
        }

        @Test
        @DisplayName("or nothing")
        void shouldReturnEmptyWhenNameDoesNotExist() {
            Optional<PermissionEntity> result = permissionRepository.findByName("NON_EXISTENT_PERMISSION");
            assertThat(result).isEmpty();
        }
    }

    @Nested
    @DisplayName("knows whether a name is taken")
    class ExistsByName {
        @Test
        @DisplayName("and it is")
        void shouldReturnTrueWhenNameExists() {
            PermissionEntity permission = initPermission("ROLE_READ", "role:read");
            boolean exists = permissionRepository.existsByName(permission.getName());
            assertThat(exists).isTrue();
        }

        @Test
        @DisplayName("and it is not")
        void shouldReturnFalseWhenNameDoesNotExist() {
            boolean exists = permissionRepository.existsByName("NON_EXISTENT_PERMISSION");
            assertThat(exists).isFalse();
        }
    }

    @Nested
    @DisplayName("knows whether a slug is taken")
    class ExistsBySlug {
        @Test
        @DisplayName("and it is")
        void shouldReturnTrueWhenSlugExists() {
            PermissionEntity permission = initPermission("PERMISSION_READ", "permission:read");
            boolean exists = permissionRepository.existsBySlug(permission.getSlug());
            assertThat(exists).isTrue();
        }

        @Test
        @DisplayName("and it is not")
        void shouldReturnFalseWhenSlugDoesNotExist() {
            boolean exists = permissionRepository.existsBySlug("non:existent:slug");
            assertThat(exists).isFalse();
        }
    }

    @Nested
    @DisplayName("searches")
    class FindAll {
        @Test
        @DisplayName("by all filters together")
        void shouldFilterPermissionsByNameModuleAndStatus() {
            PermissionEntity p1 = createSamplePermission("AUTH_LOGIN_READ", "auth:login:read");
            p1.setModule("AUTHENTICATION");
            p1.setAction("login-read");
            p1.setIsActive(true);
            permissionRepository.insert(p1);
            PermissionEntity p2 = createSamplePermission("AUTH_LOGIN_WRITE", "auth:login:write");
            p2.setModule("AUTHENTICATION");
            p2.setAction("login-write");
            p2.setIsActive(false);
            permissionRepository.insert(p2);
            PermissionFilterDTO filter = new PermissionFilterDTO();
            filter.setName("AUTH");
            filter.setModule(Set.of("AUTHENTICATION"));
            filter.setIsActive(true);
            filter.setPage(0);
            filter.setSize(10);
            Page<PermissionEntity> page = permissionRepository.findAll(filter);
            assertThat(page.getTotalElements()).isEqualTo(1);
            assertThat(page.getContent()).extracting(PermissionEntity::getName)
                    .contains("AUTH_LOGIN_READ").doesNotContain("AUTH_LOGIN_WRITE");
        }
    }

    @Nested
    @DisplayName("deletes")
    class Delete {
        @Test
        @DisplayName("one that is there")
        void shouldDeleteByIdWhenPermissionExists() {
            PermissionEntity permission = initPermission("PERMISSION_TO_DELETE", "permission:delete");
            int deleted = permissionRepository.deleteById(permission.getId());
            assertThat(deleted).isGreaterThan(0);
            assertThat(permissionRepository.existsByName("PERMISSION_TO_DELETE")).isFalse();
        }

        @Test
        @DisplayName("nothing when there is no such id")
        void shouldReturnZeroWhenDeletingByNonExistentId() {
            int deleted = permissionRepository.deleteById(UUID.randomUUID());
            assertThat(deleted).isEqualTo(0);
        }
    }

    @Test
    @DisplayName("finds the permissions that count, in the order of their slugs")
    void findsActive() {
        List<PermissionEntity> active = Stream.of(initPermission(null), initPermission(null))
                .sorted(Comparator.comparing(PermissionEntity::getSlug)).toList();
        PermissionEntity off = createSamplePermissionEntity(null);
        off.setIsActive(false);
        permissionRepository.insert(off);
        PermissionEntity gone = initPermission(null);
        permissionRepository.deleteById(gone.getId());
        Set<String> slugs = Stream.concat(active.stream(), Stream.of(off, gone))
                .map(PermissionEntity::getSlug).collect(Collectors.toSet());
        slugs.add("nothing:at-all");

        assertThat(permissionRepository.findActive(slugs)).usingRecursiveComparison().isEqualTo(active);
    }
}
