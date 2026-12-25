package org.janus.shared.infrastructure.persistence.jdbc;

import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import org.janus.modules.authorization.application.dto.role.RoleFilterDTO;
import org.janus.modules.authorization.domain.entity.RoleEntity;
import org.janus.modules.authorization.port.out.RoleRepository;
import org.janus.shared.domain.exception.OptimisticLockException;
import org.janus.shared.domain.page.Page;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Contract every repository inherits, exercised through the roles table.
 */
@QuarkusTest
@Tag("integration")
@DisplayName("GenericJdbcRepository")
class GenericJdbcRepositoryTest {

    @Inject
    RoleRepository repository;

    private String prefix;
    private RoleEntity first;
    private RoleEntity second;
    private RoleEntity third;

    @BeforeEach
    void insertRoles() {
        prefix = "generic-" + UUID.randomUUID() + "-";
        first = repository.insert(role("a", true));
        second = repository.insert(role("b", false));
        third = repository.insert(role("c", true));
    }

    @AfterEach
    void removeRoles() {
        repository.deleteAllForceById(List.of(first.getId(), second.getId(), third.getId()));
    }

    private RoleEntity role(String suffix, boolean active) {
        RoleEntity role = new RoleEntity();
        role.setName(prefix + suffix);
        role.setSlug(prefix + suffix);
        role.setIsActive(active);
        return role;
    }

    private RoleFilterDTO filter() {
        RoleFilterDTO filter = new RoleFilterDTO();
        filter.setName(prefix);
        filter.setOrders(List.of("name"));
        return filter;
    }

    private List<String> suffixes(Page<RoleEntity> page) {
        return page.getContent().stream().map(role -> role.getName().substring(prefix.length())).toList();
    }

    @Test
    @DisplayName("goes through all rows that are not deleted, some at a time")
    void goesThroughAll() {
        repository.deleteById(second.getId());
        List<UUID> found = new ArrayList<>();
        for (List<UUID> part = repository.findIdsAfter(null, 7); !part.isEmpty();
                part = repository.findIdsAfter(part.getLast(), 7)) {
            assertThat(part).hasSizeLessThan(8);
            found.addAll(part);
        }

        assertThat(found).doesNotHaveDuplicates().contains(first.getId(), third.getId())
                .doesNotContain(second.getId()).hasSize((int) repository.count());
    }

    @Nested
    @DisplayName("save")
    class Save {

        @Test
        @DisplayName("refreshes the version so the same object can be saved again")
        void refreshesTheVersion() {
            first.setDescription("one");
            RoleEntity saved = repository.save(first);
            assertThat(saved.getVersion()).isEqualTo(1L);

            saved.setDescription("two");
            RoleEntity savedAgain = repository.save(saved);

            assertThat(savedAgain.getVersion()).isEqualTo(2L);
            assertThat(repository.findById(first.getId())).hasValueSatisfying(stored -> {
                assertThat(stored.getDescription()).isEqualTo("two");
                assertThat(stored.getVersion()).isEqualTo(savedAgain.getVersion());
                assertThat(stored.getUpdatedAt()).isEqualTo(savedAgain.getUpdatedAt());
            });
        }

        @Test
        @DisplayName("rejects an object read before someone else changed the row")
        void rejectsStaleObject() {
            RoleEntity stale = repository.findById(first.getId()).orElseThrow();
            first.setDescription("winner");
            repository.save(first);

            stale.setDescription("loser");

            assertThatThrownBy(() -> repository.save(stale))
                    .isInstanceOf(OptimisticLockException.class)
                    .hasMessageContaining(first.getId().toString());
            assertThat(repository.findById(first.getId()).orElseThrow().getDescription()).isEqualTo("winner");
        }

        @ParameterizedTest(name = "for good: {0}")
        @ValueSource(booleans = {true, false})
        @DisplayName("does not bring back what somebody deleted in the meantime")
        void leavesDeletedAlone(boolean forGood) {
            RoleEntity stale = repository.findById(first.getId()).orElseThrow();
            if (forGood) {
                repository.deleteForceById(first.getId());
            } else {
                repository.deleteById(first.getId());
            }

            assertThatThrownBy(() -> repository.save(stale)).isInstanceOf(OptimisticLockException.class);

            assertThat(repository.findById(first.getId())).isEmpty();
        }
    }

    @Nested
    @DisplayName("soft delete")
    class SoftDelete {

        @Test
        @DisplayName("hides the row until it is restored")
        void hidesAndRestores() {
            assertThat(repository.deleteById(first.getId())).isOne();
            assertThat(repository.deleteById(first.getId())).isZero();

            assertThat(repository.findById(first.getId())).isEmpty();
            assertThat(repository.existsById(first.getId())).isFalse();
            assertThat(repository.existsAllByIds(List.of(first.getId(), second.getId()))).isFalse();
            assertThat(repository.findByIdWithDeleted(first.getId())).get().matches(RoleEntity::isDeleted);
            assertThat(repository.findAllDeleted()).contains(first);

            assertThat(repository.restoreById(first.getId())).isOne();
            assertThat(repository.findById(first.getId())).isPresent();
        }

        @Test
        @DisplayName("respects the expected version")
        void respectsVersion() {
            assertThat(repository.deleteById(first.getId(), 99)).isZero();
            assertThat(repository.deleteById(first.getId(), first.getVersion())).isOne();
        }

        @Test
        @DisplayName("handles several rows at once")
        void handlesSeveralRows() {
            List<UUID> ids = List.of(first.getId(), second.getId());

            assertThat(repository.deleteAllById(ids)).isEqualTo(2);
            assertThat(repository.restoreAllByIds(ids)).isEqualTo(2);
            assertThat(repository.deleteAllForceById(ids)).isEqualTo(2);
            assertThat(repository.findByIdWithDeleted(first.getId())).isEmpty();
            assertThat(repository.deleteAllById(List.of())).isZero();
        }
    }

    @Nested
    @DisplayName("paged search")
    class PagedSearch {

        @Test
        @DisplayName("applies every requested ordering, in order")
        void appliesEveryOrdering() {
            RoleFilterDTO filter = filter();
            filter.setOrders(List.of("isActive,name"));

            assertThat(suffixes(repository.findAll(filter))).containsExactly("b", "a", "c");
        }

        @Test
        @DisplayName("returns the requested slice and the total")
        void returnsSlice() {
            RoleFilterDTO filter = filter();
            filter.setPage(1);
            filter.setSize(2);

            Page<RoleEntity> page = repository.findAll(filter);

            assertThat(suffixes(page)).containsExactly("c");
            assertThat(page.getTotalElements()).isEqualTo(3);
            assertThat(page.getTotalPages()).isEqualTo(2);
            assertThat(page.isLast()).isTrue();
        }

        @Test
        @DisplayName("shows deleted rows only when asked to")
        void showsDeletedRowsOnDemand() {
            repository.deleteById(second.getId());

            assertThat(suffixes(repository.findAll(filter()))).containsExactly("a", "c");

            RoleFilterDTO withDeleted = filter();
            withDeleted.setSeeDeleted(true);
            assertThat(suffixes(repository.findAll(withDeleted))).containsExactly("a", "b", "c");

            withDeleted.setDeletedAtMin(OffsetDateTime.now().minusMinutes(5));
            assertThat(suffixes(repository.findAll(withDeleted))).containsExactly("b");
        }

        @Test
        @DisplayName("filters by version and dates")
        void filtersByVersionAndDates() {
            repository.save(first);

            RoleFilterDTO changed = filter();
            changed.setVersionMin(1L);
            assertThat(suffixes(repository.findAll(changed))).containsExactly("a");

            RoleFilterDTO future = filter();
            future.setCreatedAtMin(OffsetDateTime.now().plusHours(1));
            assertThat(repository.findAll(future).getContent()).isEmpty();
        }
    }
}
