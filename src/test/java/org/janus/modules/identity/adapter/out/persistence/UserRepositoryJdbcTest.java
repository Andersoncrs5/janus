package org.janus.modules.identity.adapter.out.persistence;

import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.test.junit.QuarkusTest;
import org.janus.modules.identity.application.dto.user.UserFilterDTO;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.shared.domain.exception.OptimisticLockException;
import org.janus.shared.domain.page.Page;
import org.janus.support.BaseTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@QuarkusTest
@Tag("integration")
@DisplayName("The users in the database")
public class UserRepositoryJdbcTest extends BaseTest {

    @Nested
    @DisplayName("searches")
    class FindAll {

        @Test
        @DisplayName("page by page, with filters")
        void shouldReturnPagedUsersWithFilters() {
            UserEntity user1 = userRepository.insert(UserEntity.builder()
                    .email("filter.test1@janus.org")
                    .username("filteruser1")
                    .fullName("Alice Filter")
                    .isActive(true)
                    .isEmailVerified(true)
                    .build());

            UserEntity user2 = userRepository.insert(UserEntity.builder()
                    .email("filter.test2@janus.org")
                    .username("filteruser2")
                    .fullName("Bob Filter")
                    .isActive(false)
                    .isEmailVerified(false)
                    .build());

            UserFilterDTO filter = UserFilterDTO.builder()
                    .email("filter.test1@janus.org")
                    .isActive(true)
                    .orders(List.of("createdAt"))
                    .page(0)
                    .size(10)
                    .build();

            Page<UserEntity> result = userRepository.findAll(filter);

            assertThat(result).isNotNull();
            assertThat(result.getContent()).extracting(UserEntity::getId).contains(user1.getId());
            assertThat(result.getContent()).extracting(UserEntity::getId).doesNotContain(user2.getId());
        }

        @Test
        @DisplayName("an empty page when nothing fits")
        void shouldReturnEmptyPageWhenNoUsersMatchFilter() {
            UserFilterDTO filter = UserFilterDTO.builder()
                    .username("nonexistent_filter_user")
                    .page(0)
                    .size(10)
                    .build();

            Page<UserEntity> result = userRepository.findAll(filter);

            assertThat(result).isNotNull();
            assertThat(result.getContent()).isEmpty();
            assertThat(result.getTotalElements()).isEqualTo(0);
        }
    }

    @Nested
    @DisplayName("inserts")
    class Insert {

        @Test
        @DisplayName("with a new id when there is none")
        void shouldInsertUserWithGeneratedIdWhenIdIsNull() {
            UserEntity user = createSampleUser();
            user.setId(null);

            UserEntity savedUser = userRepository.insert(user);

            assertThat(savedUser).isNotNull();
            assertThat(savedUser.getId()).isNotNull();
            assertThat(savedUser.getVersion()).isEqualTo(0L);

            Optional<UserEntity> fetched = userRepository.findById(savedUser.getId());
            assertThat(fetched).isPresent();
            assertThat(fetched.get().getEmail()).isEqualTo(user.getEmail());
            assertThat(fetched.get().getUsername()).isEqualTo(user.getUsername());
        }

        @Test
        @DisplayName("with the id that it has")
        void shouldInsertUserWithProvidedId() {
            UserEntity user = createSampleUser();
            UUID customId = user.getId();

            UserEntity savedUser = userRepository.insert(user);

            assertThat(savedUser.getId()).isEqualTo(customId);

            Optional<UserEntity> fetched = userRepository.findById(customId);
            assertThat(fetched).isPresent();
            assertThat(fetched.get().getId()).isEqualTo(customId);
        }

        @Test
        @DisplayName("every field")
        void shouldPersistAllFieldsCorrectly() {
            OffsetDateTime lastLoginAt = OffsetDateTime.now().minusDays(1);

            UserEntity user = UserEntity.builder()
                    .id(UUID.randomUUID())
                    .email("full.fields@janus.org")
                    .username("fullfields")
                    .fullName("Full Fields User")
                    .isActive(true)
                    .isEmailVerified(true)
                    .lastLoginAt(lastLoginAt)
                    .build();

            UserEntity saved = userRepository.insert(user);

            Optional<UserEntity> fetched = userRepository.findById(saved.getId());
            assertThat(fetched).isPresent();
            UserEntity found = fetched.get();

            assertThat(found.getEmail()).isEqualTo("full.fields@janus.org");
            assertThat(found.getUsername()).isEqualTo("fullfields");
            assertThat(found.getFullName()).isEqualTo("Full Fields User");
            assertThat(found.getIsActive()).isTrue();
            assertThat(found.getIsEmailVerified()).isTrue();
            assertThat(found.getLastLoginAt()).isNotNull();
        }
    }

    @Test
    @DisplayName("recordLogin refuses who is not active, was deleted or never existed")
    void refusesLogin() {
        OffsetDateTime at = OffsetDateTime.now();
        UserEntity inactive = initUser();
        inactive.setIsActive(false);
        userRepository.save(inactive);
        UserEntity deleted = initUser();
        userRepository.deleteById(deleted.getId());

        assertThat(Stream.of(inactive.getId(), deleted.getId(), UUID.randomUUID()))
                .noneMatch(id -> userRepository.recordLogin(id, at));
        assertThat(userRepository.findById(inactive.getId()).orElseThrow().getLastLoginAt()).isNull();
    }

    @Test
    @DisplayName("recordLogin keeps the time of the login and does not take it for a change of the user")
    void recordsLogin() {
        UserEntity user = initUser();
        UserEntity other = initUser();
        OffsetDateTime at = OffsetDateTime.now().plusHours(1).truncatedTo(ChronoUnit.MICROS);

        assertThat(userRepository.recordLogin(user.getId(), at)).isTrue();

        assertThat(userRepository.findById(user.getId()).orElseThrow())
                .returns(at.toInstant(), found -> found.getLastLoginAt().toInstant())
                .returns(user.getUpdatedAt(), UserEntity::getUpdatedAt)
                .returns(user.getVersion(), UserEntity::getVersion);
        assertThat(userRepository.findById(other.getId()).orElseThrow().getLastLoginAt()).isNull();
    }

    @Nested
    @DisplayName("saves")
    class Save {

        @Test
        @DisplayName("what is not there yet")
        void shouldInsertWhenUserDoesNotExist() {
            UserEntity user = createSampleUser();

            UserEntity result = userRepository.save(user);

            assertThat(result.getId()).isNotNull();
            assertThat(userRepository.existsById(result.getId())).isTrue();
        }

        @Test
        @DisplayName("what is there already")
        void shouldUpdateWhenUserAlreadyExists() {
            UserEntity user = initUser();

            user.setFullName("Updated Full Name");

            UserEntity updated = userRepository.save(user);

            assertThat(updated.getFullName()).isEqualTo("Updated Full Name");

            Optional<UserEntity> fetched = userRepository.findById(user.getId());
            assertThat(fetched).isPresent();
            assertThat(fetched.get().getFullName()).isEqualTo("Updated Full Name");
        }

        @Test
        @DisplayName("nothing with an old version")
        void shouldThrowExceptionWhenOptimisticLockFails() {
            UserEntity user = initUser();

            user.setVersion(99L);

            assertThatThrownBy(() -> userRepository.save(user))
                    .isInstanceOf(OptimisticLockException.class);
        }
    }

    @Nested
    @DisplayName("finds one by its id")
    class FindById {

        @Test
        @DisplayName("that is there")
        void shouldReturnUserWhenExists() {
            UserEntity user = initUser();

            Optional<UserEntity> result = userRepository.findById(user.getId());

            assertThat(result).isPresent();
            assertThat(result.get().getId()).isEqualTo(user.getId());
        }

        @Test
        @DisplayName("or nothing")
        void shouldReturnEmptyWhenDoesNotExist() {
            Optional<UserEntity> result = userRepository.findById(UUID.randomUUID());

            assertThat(result).isEmpty();
        }
    }

    @Nested
    @DisplayName("finds one by the e-mail address")
    class FindByEmail {

        @Test
        @DisplayName("in whatever case it is written")
        void shouldFindUserByEmailCaseInsensitive() {
            UserEntity user = initUser();

            Optional<UserEntity> resultUpper = userRepository.findByEmail(user.getEmail().toUpperCase());
            Optional<UserEntity> resultLower = userRepository.findByEmail(user.getEmail().toLowerCase());

            assertThat(resultUpper).isPresent();
            assertThat(resultLower).isPresent();
            assertThat(resultUpper.get().getId()).isEqualTo(user.getId());
        }

        @Test
        @DisplayName("or nobody")
        void shouldReturnEmptyWhenEmailNotFound() {
            Optional<UserEntity> result = userRepository.findByEmail("nonexistent@janus.org");

            assertThat(result).isEmpty();
        }
    }

    @Nested
    @DisplayName("knows whether there is one with an id")
    class ExistsById {

        @Test
        @DisplayName("and it is")
        void shouldReturnTrueWhenIdExists() {
            UserEntity user = initUser();

            boolean exists = userRepository.existsById(user.getId());

            assertThat(exists).isTrue();
        }

        @Test
        @DisplayName("and it is not")
        void shouldReturnFalseWhenIdDoesNotExist() {
            boolean exists = userRepository.existsById(UUID.randomUUID());

            assertThat(exists).isFalse();
        }
    }

    @Nested
    @DisplayName("deletes")
    class DeleteOperations {

        @Test
        @DisplayName("one")
        void shouldDeleteById() {
            UserEntity user = initUser();

            int rowsDeleted = userRepository.deleteById(user.getId());

            assertThat(rowsDeleted).isEqualTo(1);
            assertThat(userRepository.existsById(user.getId())).isFalse();
        }

        @Test
        @DisplayName("nothing when there is no such id")
        void shouldReturnZeroWhenDeleteNonExistentId() {
            int rowsDeleted = userRepository.deleteById(UUID.randomUUID());

            assertThat(rowsDeleted).isEqualTo(0);
        }

        @Test
        @DisplayName("many at once")
        void shouldDeleteAllById() {
            UserEntity u1 = initUser();
            UserEntity u2 = initUser();
            UserEntity u3 = initUser();

            int rowsDeleted = userRepository.deleteAllById(List.of(u1.getId(), u2.getId()));

            assertThat(rowsDeleted).isEqualTo(2);
            assertThat(userRepository.existsById(u1.getId())).isFalse();
            assertThat(userRepository.existsById(u2.getId())).isFalse();
            assertThat(userRepository.existsById(u3.getId())).isTrue();
        }

        @Test
        @DisplayName("deletes every user, and the rollback gives them back to the other tests")
        void shouldDeleteAll() {
            UserEntity user = initUser();

            QuarkusTransaction.begin();
            try {
                assertThat(userRepository.deleteAll()).isPositive();
                assertThat(userRepository.count()).isZero();
            } finally {
                QuarkusTransaction.rollback();
            }

            assertThat(userRepository.existsById(user.getId())).isTrue();
        }
    }
}
