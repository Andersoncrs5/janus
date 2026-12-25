package org.janus.modules.authorization.adapter.out.persistence;

import io.quarkus.test.junit.QuarkusTest;
import org.janus.modules.authorization.application.dto.role.RoleFilterDTO;
import org.janus.modules.authorization.domain.entity.RoleEntity;
import org.janus.shared.domain.exception.OptimisticLockException;
import org.janus.shared.domain.page.Page;
import org.janus.support.BaseTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@QuarkusTest
@Tag("integration")
@DisplayName("The roles in the database")
public class RoleRepositoryJdbcTest extends BaseTest {

    @Nested
    @DisplayName("inserts")
    class Insert {

        @Test
        @DisplayName("with a new id when there is none")
        void shouldInsertRoleWithGeneratedIdWhenIdIsNull() {
            RoleEntity role = createSampleRole("ROLE_ADMIN", "admin");
            role.setId(null);

            RoleEntity saved = roleRepository.insert(role);

            assertThat(saved).isNotNull();
            assertThat(saved.getId()).isNotNull();
            assertThat(saved.getVersion()).isEqualTo(0L);

            Optional<RoleEntity> fetched = roleRepository.findByName("ROLE_ADMIN");
            assertThat(fetched).isPresent();
            assertThat(fetched.get().getSlug()).containsIgnoringCase("admin");
        }

        @Test
        @DisplayName("with the id that it has")
        void shouldInsertRoleWithProvidedId() {
            RoleEntity role = createSampleRole("ROLE_USER", "user");
            UUID customId = role.getId();

            RoleEntity saved = roleRepository.insert(role);

            assertThat(saved.getId()).isEqualTo(customId);

            Optional<RoleEntity> fetched = roleRepository.findByName("ROLE_USER");
            assertThat(fetched).isPresent();
            assertThat(fetched.get().getId()).isEqualTo(customId);
        }
    }

    @Nested
    @DisplayName("saves")
    class Save {

        @Test
        @DisplayName("what is not there yet")
        void shouldInsertWhenRoleDoesNotExist() {
            RoleEntity role = createSampleRole("ROLE_MANAGER", "manager");

            RoleEntity result = roleRepository.save(role);

            assertThat(result.getId()).isNotNull();
            assertThat(roleRepository.existsByName("ROLE_MANAGER")).isTrue();
        }

        @Test
        @DisplayName("what is there already")
        void shouldUpdateWhenRoleAlreadyExists() {
            RoleEntity role = initRole("ROLE_OPERATOR", "operator");

            role.setDescription("New description");
            role.setIsActive(false);

            RoleEntity updated = roleRepository.save(role);

            assertThat(updated.getDescription()).isEqualTo("New description");

            Optional<RoleEntity> fetched = roleRepository.findByName("ROLE_OPERATOR");
            assertThat(fetched).isPresent();
            assertThat(fetched.get().getDescription()).isEqualTo("New description");
            assertThat(fetched.get().getIsActive()).isFalse();
        }

        @Test
        @DisplayName("nothing with an old version")
        void shouldThrowExceptionWhenOptimisticLockFails() {
            RoleEntity role = initRole("ROLE_GUEST", "guest");

            role.setVersion(99L);

            assertThatThrownBy(() -> roleRepository.save(role))
                    .isInstanceOf(OptimisticLockException.class);
        }
    }

    @Nested
    @DisplayName("finds one by its name")
    class FindByName {

        @Test
        @DisplayName("that is there")
        void shouldReturnRoleWhenNameExists() {
            RoleEntity role = initRole("ROLE_AUDITOR", "auditor");

            Optional<RoleEntity> result = roleRepository.findByName("ROLE_AUDITOR");

            assertThat(result).isPresent();
            assertThat(result.get().getId()).isEqualTo(role.getId());
            assertThat(result.get().getSlug()).containsIgnoringCase("auditor");
        }

        @Test
        @DisplayName("or nothing")
        void shouldReturnEmptyWhenNameDoesNotExist() {
            Optional<RoleEntity> result = roleRepository.findByName("NON_EXISTENT_ROLE");

            assertThat(result).isEmpty();
        }
    }

    @Nested
    @DisplayName("knows whether a name is taken")
    class ExistsByName {

        @Test
        @DisplayName("and it is")
        void shouldReturnTrueWhenNameExists() {
            RoleEntity role = initRole("ROLE_SUPPORT", "support");

            boolean exists = roleRepository.existsByName(role.getName());

            assertThat(exists).isTrue();
        }

        @Test
        @DisplayName("and it is not")
        void shouldReturnFalseWhenNameDoesNotExist() {
            boolean exists = roleRepository.existsByName("NON_EXISTENT_ROLE");

            assertThat(exists).isFalse();
        }
    }

    @Nested
    @DisplayName("searches")
    class FindAll {

        @Test
        @DisplayName("by all filters together")
        void shouldFilterRolesByNameAndStatus() {
            String key = "filter-" + UUID.randomUUID();
            RoleEntity active = roleRepository.insert(createSampleRole(key + "-admin", "admin", true));
            roleRepository.insert(createSampleRole(key + "-guest", "guest", false));

            RoleFilterDTO filter = new RoleFilterDTO();
            filter.setName(key);
            filter.setIsActive(true);

            Page<RoleEntity> page = roleRepository.findAll(filter);

            assertThat(page.getTotalElements()).isEqualTo(1);
            assertThat(page.getContent()).extracting(RoleEntity::getId).containsExactly(active.getId());
        }
    }

    @Nested
    @DisplayName("deletes")
    class Delete {

        @Test
        @DisplayName("one that is there")
        void shouldDeleteByIdWhenRoleExists() {
            RoleEntity role = initRole("ROLE_TO_DELETE", "to-delete");

            int deleted = roleRepository.deleteById(role.getId());

            assertThat(deleted > 0).isTrue();
            assertThat(roleRepository.existsByName("ROLE_TO_DELETE")).isFalse();
        }

        @Test
        @DisplayName("nothing when there is no such id")
        void shouldReturnFalseWhenDeletingByNonExistentId() {
            int deleted = roleRepository.deleteById(UUID.randomUUID());

            assertThat(deleted > 0).isFalse();
        }
    }
}
