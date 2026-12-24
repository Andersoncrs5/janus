package org.janus.modules.authentication.adapter.out.persistence;

import io.quarkus.test.junit.QuarkusTest;
import org.janus.modules.authentication.application.dto.session.SessionFilterDTO;
import org.janus.modules.authentication.domain.entity.SessionEntity;
import org.janus.modules.authentication.domain.session.Authentication;
import org.janus.modules.authentication.domain.session.AuthenticationMethod;
import org.janus.shared.domain.client.ClientInfo;
import org.janus.shared.domain.exception.OptimisticLockException;
import org.janus.shared.domain.page.Page;
import org.janus.support.BaseTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@QuarkusTest
public class SessionRepositoryJdbcTest extends BaseTest {

    @Nested
    class FindAll {
        @Test
        void shouldReturnEmptyPageWhenNoSessionMatchesFilter() {
            SessionFilterDTO filter = new SessionFilterDTO();
            filter.setUserId(UUID.randomUUID());
            filter.setPage(0);
            filter.setSize(10);

            Page<SessionEntity> page = sessionRepository.findAll(filter);

            assertThat(page.getContent()).isEmpty();
            assertThat(page.getTotalElements()).isZero();
        }
    }

    @Test
    @DisplayName("insert keeps where the session comes from and how it was authenticated")
    void inserts() {
        SessionEntity session = createSampleSession(initUser().getId());
        session.setAuthentication(new Authentication(OffsetDateTime.now().truncatedTo(ChronoUnit.MICROS),
                Set.of(AuthenticationMethod.PASSWORD, AuthenticationMethod.ONE_TIME_CODE)));

        SessionEntity saved = sessionRepository.insert(session);

        assertThat(saved.getId()).isNotNull();
        assertThat(sessionRepository.findById(saved.getId())).get()
                .usingRecursiveComparison()
                .withComparatorForType(OffsetDateTime.timeLineOrder(), OffsetDateTime.class)
                .isEqualTo(saved);
        assertThat(saved)
                .returns(session.getUserId(), SessionEntity::getUserId)
                .returns("192.168.1.1", SessionEntity::getIpAddress)
                .returns("Mozilla/5.0 (Windows NT 10.0; Win64; x64)", SessionEntity::getUserAgent)
                .returns(session.getAuthentication().methods(), it -> it.getAuthentication().methods());
    }

    @Nested
    class Save {

        @Test
        void shouldInsertWhenSessionDoesNotExist() {
            SessionEntity session = createSampleSession(initUser().getId());

            SessionEntity saved = sessionRepository.save(session);

            assertThat(saved.getId()).isNotNull();
            assertThat(sessionRepository.findById(saved.getId())).isPresent();
        }

        @Test
        void shouldUpdateWhenSessionExists() {
            SessionEntity session = initSession(initUser().getId());

            session.setIsRevoked(true);
            session.setIpAddress("10.0.0.1");

            SessionEntity updated = sessionRepository.save(session);

            assertThat(updated.getIsRevoked()).isTrue();
            assertThat(updated.getVersion()).isEqualTo(1L);

            Optional<SessionEntity> fetched = sessionRepository.findById(session.getId());
            assertThat(fetched).isPresent();
            assertThat(fetched.get().getIsRevoked()).isTrue();
            assertThat(fetched.get().getIpAddress()).isEqualTo("10.0.0.1");
            assertThat(fetched.get().getVersion()).isEqualTo(1L);
        }

        @Test
        void shouldThrowExceptionWhenOptimisticLockFails() {
            SessionEntity session = initSession(initUser().getId());
            session.setVersion(99L);

            assertThatThrownBy(() -> sessionRepository.save(session))
                    .isInstanceOf(OptimisticLockException.class);
        }
    }

    @Nested
    class FindById {

        @Test
        void shouldReturnSessionWhenIdExists() {
            SessionEntity session = initSession(initUser().getId());

            Optional<SessionEntity> fetched = sessionRepository.findById(session.getId());

            assertThat(fetched).isPresent();
            assertThat(fetched.get().getId()).isEqualTo(session.getId());
        }

        @Test
        void shouldReturnEmptyWhenIdDoesNotExist() {
            Optional<SessionEntity> fetched = sessionRepository.findById(UUID.randomUUID());

            assertThat(fetched).isEmpty();
        }
    }

    @Test
    @DisplayName("findActive finds the session of the user until it is ended or expires")
    void findsActive() {
        SessionEntity session = initSession(initUser().getId());
        OffsetDateTime end = session.getExpiresAt();

        assertThat(sessionRepository.findActive(session.getId(), session.getUserId(), end.minusSeconds(1)))
                .contains(session);
        assertThat(sessionRepository.findActive(session.getId(), session.getUserId(), end)).isEmpty();
        assertThat(sessionRepository.findActive(session.getId(), UUID.randomUUID(), end.minusSeconds(1))).isEmpty();
        assertThat(sessionRepository.findActive(UUID.randomUUID(), session.getUserId(), end.minusSeconds(1))).isEmpty();

        sessionRepository.revokeById(session.getId());

        assertThat(sessionRepository.findActive(session.getId(), session.getUserId(), end.minusSeconds(1))).isEmpty();
    }

    @Test
    @DisplayName("authenticate records that the user proved again who they are, unless the session ended")
    void authenticates() {
        SessionEntity session = initSession(initUser().getId());
        Authentication again = new Authentication(session.getAuthentication().at().plusHours(1),
                Set.of(AuthenticationMethod.PASSWORD, AuthenticationMethod.ONE_TIME_CODE));

        SessionEntity changed = sessionRepository.authenticate(session.getId(), again).orElseThrow();

        assertThat(changed).usingRecursiveComparison()
                .isEqualTo(sessionRepository.findById(session.getId()).orElseThrow());
        assertThat(changed.getAuthentication()).isEqualTo(again);
        assertThat(changed.getLastUsedAt()).isEqualTo(session.getLastUsedAt());

        sessionRepository.revokeById(session.getId());

        assertThat(sessionRepository.authenticate(session.getId(), session.getAuthentication())).isEmpty();
    }

    @Nested
    @DisplayName("renew")
    class Renew {

        private static final ClientInfo CLIENT = new ClientInfo("10.0.0.7", "JUnit");

        @Test
        @DisplayName("records when and where from the session was used")
        void renews() {
            SessionEntity session = initSession(initUser().getId());
            OffsetDateTime now = OffsetDateTime.now().plusHours(1).truncatedTo(ChronoUnit.MILLIS);

            SessionEntity renewed = sessionRepository.renew(session.getId(), CLIENT, now).orElseThrow();

            SessionEntity found = sessionRepository.findById(session.getId()).orElseThrow();
            assertThat(renewed).usingRecursiveComparison().isEqualTo(found);
            assertThat(found.getLastUsedAt()).isEqualTo(now);
            assertThat(found.getIpAddress()).isEqualTo("10.0.0.7");
            assertThat(found.getUserAgent()).isEqualTo("JUnit");
        }

        @Test
        @DisplayName("does not bring back a session that expired or was ended")
        void endedSession() {
            SessionEntity session = initSession(initUser().getId());

            assertThat(sessionRepository.renew(session.getId(), CLIENT, session.getExpiresAt())).isEmpty();

            sessionRepository.revokeById(session.getId());
            assertThat(sessionRepository.renew(session.getId(), CLIENT, OffsetDateTime.now())).isEmpty();
            assertThat(sessionRepository.findById(session.getId()).orElseThrow().getIpAddress())
                    .isEqualTo(session.getIpAddress());
        }
    }

    @Nested
    @DisplayName("findActiveByUserId")
    class FindActiveByUserId {

        @Test
        @DisplayName("leaves out the sessions that ended, expired or were not used for long")
        void active() {
            UUID userId = initUser().getId();
            OffsetDateTime now = OffsetDateTime.now();
            SessionEntity older = stored(userId, session -> session.setLastUsedAt(now.minusHours(2)));
            SessionEntity newer = stored(userId, session -> session.setLastUsedAt(now.minusHours(1)));
            stored(userId, session -> session.setLastUsedAt(now.minusDays(8)));
            stored(userId, session -> session.setIsRevoked(true));
            stored(userId, session -> {
                session.setCreatedAt(now.minusDays(2));
                session.setExpiresAt(now.minusDays(1));
            });
            initSession(initUser().getId());

            assertThat(sessionRepository.findActiveByUserId(userId, now, now.minusDays(7)))
                    .extracting(SessionEntity::getId)
                    .containsExactly(newer.getId(), older.getId());
        }

        private SessionEntity stored(UUID userId, Consumer<SessionEntity> changes) {
            SessionEntity session = createSampleSession(userId);
            changes.accept(session);
            return sessionRepository.insert(session);
        }
    }

    @Nested
    class RevokeOperations {

        @Test
        void shouldRevokeById() {
            SessionEntity session = initSession(initUser().getId());

            int affectedRows = sessionRepository.revokeById(session.getId());

            assertThat(affectedRows).isEqualTo(1);

            Optional<SessionEntity> fetched = sessionRepository.findById(session.getId());
            assertThat(fetched).isPresent();
            assertThat(fetched.get().getIsRevoked()).isTrue();
        }

        @Test
        @DisplayName("revokeLeastUsed keeps the sessions used most recently")
        void revokesLeastUsed() {
            UUID userId = initUser().getId();
            OffsetDateTime now = OffsetDateTime.now();
            List<SessionEntity> sessions = Stream.of(3, 1, 4, 2).map(hoursAgo -> {
                SessionEntity session = createSampleSession(userId);
                session.setLastUsedAt(now.minusHours(hoursAgo));
                return sessionRepository.insert(session);
            }).toList();
            SessionEntity expired = createSampleSession(userId);
            expired.setCreatedAt(now.minusDays(2));
            expired.setExpiresAt(now.minusDays(1));
            sessionRepository.insert(expired);
            SessionEntity ofAnotherUser = initSession(initUser().getId());

            assertThat(sessionRepository.revokeLeastUsed(userId, 2, now)).isEqualTo(2);

            assertThat(sessions).extracting(session -> sessionRepository.findActive(session.getId(), userId, now).isPresent())
                    .containsExactly(false, true, false, true);
            assertThat(sessionRepository.findById(expired.getId()).orElseThrow().getIsRevoked()).isFalse();
            assertThat(sessionRepository.findActive(ofAnotherUser.getId(), ofAnotherUser.getUserId(), now)).isPresent();
        }

        private boolean isActive(SessionEntity session) {
            return sessionRepository.findActive(session.getId(), session.getUserId(), OffsetDateTime.now()).isPresent();
        }

        @Test
        @DisplayName("revoke ends a session once, and only for its user")
        void revokesOne() {
            SessionEntity session = initSession(initUser().getId());

            assertThat(sessionRepository.revoke(session.getId(), UUID.randomUUID())).isZero();
            assertThat(isActive(session)).isTrue();

            assertThat(sessionRepository.revoke(session.getId(), session.getUserId())).isEqualTo(1);
            assertThat(isActive(session)).isFalse();
            assertThat(sessionRepository.revoke(session.getId(), session.getUserId())).isZero();
        }

        @Test
        @DisplayName("revokeOthers keeps one session, and revokeAllByUserId none")
        void revokesMany() {
            UUID userId = initUser().getId();
            SessionEntity kept = initSession(userId);
            SessionEntity first = initSession(userId);
            SessionEntity second = initSession(userId);
            SessionEntity ofAnotherUser = initSession(initUser().getId());

            assertThat(sessionRepository.revokeOthers(userId, kept.getId())).isEqualTo(2);
            assertThat(List.of(kept, ofAnotherUser)).allMatch(this::isActive);
            assertThat(List.of(first, second)).noneMatch(this::isActive);

            assertThat(sessionRepository.revokeAllByUserId(userId)).isEqualTo(1);
            assertThat(isActive(kept)).isFalse();
            assertThat(isActive(ofAnotherUser)).isTrue();
        }
    }
}
