package org.janus.modules.authentication.adapter.out.persistence;

import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import org.janus.modules.authentication.application.dto.session.SessionFilterDTO;
import org.janus.modules.authentication.domain.entity.SessionEntity;
import org.janus.modules.authentication.domain.session.Authentication;
import org.janus.modules.authentication.domain.session.AuthenticationMethod;
import org.janus.modules.device.port.in.IRecognizeDeviceUseCase;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.shared.domain.client.ClientInfo;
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
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@QuarkusTest
@Tag("integration")
@DisplayName("The sessions in the database")
public class SessionRepositoryJdbcTest extends BaseTest {

    @Inject
    IRecognizeDeviceUseCase recognizeDevice;

    @Nested
    @DisplayName("searches")
    class FindAll {
        @Test
        @DisplayName("an empty page when nothing fits")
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
    @DisplayName("saves")
    class Save {

        @Test
        @DisplayName("what is not there yet")
        void shouldInsertWhenSessionDoesNotExist() {
            SessionEntity session = createSampleSession(initUser().getId());

            SessionEntity saved = sessionRepository.save(session);

            assertThat(saved.getId()).isNotNull();
            assertThat(sessionRepository.findById(saved.getId())).isPresent();
        }

        @Test
        @DisplayName("what is there already")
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
        @DisplayName("nothing with an old version")
        void shouldThrowExceptionWhenOptimisticLockFails() {
            SessionEntity session = initSession(initUser().getId());
            session.setVersion(99L);

            assertThatThrownBy(() -> sessionRepository.save(session))
                    .isInstanceOf(OptimisticLockException.class);
        }
    }

    @Nested
    @DisplayName("finds one by its id")
    class FindById {

        @Test
        @DisplayName("that is there")
        void shouldReturnSessionWhenIdExists() {
            SessionEntity session = initSession(initUser().getId());

            Optional<SessionEntity> fetched = sessionRepository.findById(session.getId());

            assertThat(fetched).isPresent();
            assertThat(fetched.get().getId()).isEqualTo(session.getId());
        }

        @Test
        @DisplayName("or nothing")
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

        sessionRepository.revoke(session.getId(), session.getUserId());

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

        sessionRepository.revoke(session.getId(), session.getUserId());

        assertThat(sessionRepository.authenticate(session.getId(), session.getAuthentication())).isEmpty();
    }

    @Nested
    @DisplayName("renew")
    class Renew {

        private static final ClientInfo CLIENT = new ClientInfo("10.0.0.7", "JUnit");
        private static final OffsetDateTime LONG_AGO = OffsetDateTime.now().minusYears(1);

        @Test
        @DisplayName("does not bring back a session that nobody used for a long time")
        void idleSession() {
            SessionEntity session = initSession(initUser().getId());
            OffsetDateTime lastUse = session.getLastUsedAt();
            OffsetDateTime now = OffsetDateTime.now();

            assertThat(sessionRepository.renew(session.getId(), CLIENT, now, lastUse)).isEmpty();
            assertThat(sessionRepository.renew(session.getId(), CLIENT, now, lastUse.minusSeconds(1))).isPresent();
        }

        @Test
        @DisplayName("records when and where from the session was used")
        void renews() {
            SessionEntity session = initSession(initUser().getId());
            OffsetDateTime now = OffsetDateTime.now().plusHours(1).truncatedTo(ChronoUnit.MILLIS);

            SessionEntity renewed = sessionRepository.renew(session.getId(), CLIENT, now, LONG_AGO).orElseThrow();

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

            assertThat(sessionRepository.renew(session.getId(), CLIENT, session.getExpiresAt(), LONG_AGO)).isEmpty();

            sessionRepository.revoke(session.getId(), session.getUserId());
            assertThat(sessionRepository.renew(session.getId(), CLIENT, OffsetDateTime.now(), LONG_AGO)).isEmpty();
            assertThat(sessionRepository.findById(session.getId()).orElseThrow().getIpAddress())
                    .isEqualTo(session.getIpAddress());
        }
    }

    @Test
    @DisplayName("knows from where and with what the user had a session, even if it is over")
    void findsPlaces() {
        UserEntity ana = initUser();
        OffsetDateTime now = OffsetDateTime.now();
        for (String address : List.of("203.0.113.9", "203.0.113.9", "198.51.100.7")) {
            sessionRepository.insert(sessionOf(ana).ipAddress(address).userAgent("Firefox")
                    .isRevoked(true).lastUsedAt(now).build());
        }
        sessionRepository.insert(sessionOf(ana).ipAddress("192.0.2.1").lastUsedAt(now.minusDays(91)).build());
        sessionRepository.insert(sessionOf(initUser()).ipAddress("192.0.2.2").lastUsedAt(now).build());

        assertThat(sessionRepository.findPlaces(ana.getId(), now.minusDays(90))).containsExactlyInAnyOrder(
                new ClientInfo("203.0.113.9", "Firefox"), new ClientInfo("198.51.100.7", "Firefox"));
    }

    private static SessionEntity.SessionEntityBuilder<?, ?> sessionOf(UserEntity user) {
        return SessionEntity.builder().userId(user.getId())
                .authentication(new Authentication(OffsetDateTime.now(), Set.of(AuthenticationMethod.PASSWORD)))
                .expiresAt(OffsetDateTime.now().plusDays(1));
    }

    @Test
    @DisplayName("records that a session was used, and not from where")
    void uses() {
        SessionEntity session = initSession(initUser().getId());
        OffsetDateTime later = session.getLastUsedAt().plusHours(1);

        sessionRepository.use(session.getId(), later);
        sessionRepository.use(session.getId(), later.minusMinutes(1));

        SessionEntity used = sessionRepository.findById(session.getId()).orElseThrow();
        assertThat(used.getLastUsedAt()).isEqualTo(later);
        assertThat(used.getIpAddress()).isEqualTo(session.getIpAddress());

        sessionRepository.revoke(session.getId(), session.getUserId());
        sessionRepository.use(session.getId(), later.plusHours(1));
        assertThat(sessionRepository.findById(session.getId()).orElseThrow().getLastUsedAt()).isEqualTo(later);
    }

    @Test
    @DisplayName("finds a session by its id while it is not over")
    void findActiveById() {
        SessionEntity session = initSession(initUser().getId());
        OffsetDateTime now = OffsetDateTime.now();
        OffsetDateTime lastUse = session.getLastUsedAt();

        assertThat(sessionRepository.findActiveById(session.getId(), now, lastUse.minusSeconds(1)))
                .get().extracting(SessionEntity::getId).isEqualTo(session.getId());
        assertThat(sessionRepository.findActiveById(session.getId(), now, lastUse)).isEmpty();
        assertThat(sessionRepository.findActiveById(session.getId(), session.getExpiresAt(), lastUse.minusSeconds(1)))
                .isEmpty();

        sessionRepository.revoke(session.getId(), session.getUserId());
        assertThat(sessionRepository.findActiveById(session.getId(), now, lastUse.minusSeconds(1))).isEmpty();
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
    @DisplayName("ends sessions")
    class RevokeOperations {

        @Test
        @DisplayName("revokeLeastUsed keeps the sessions used most recently and says which ones it ended")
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

            assertThat(sessionRepository.revokeLeastUsed(userId, 2, now))
                    .containsExactlyInAnyOrder(sessions.get(0).getId(), sessions.get(2).getId());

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

            assertThat(sessionRepository.revoke(session.getId(), UUID.randomUUID())).isEmpty();
            assertThat(isActive(session)).isTrue();

            assertThat(sessionRepository.revoke(session.getId(), session.getUserId())).containsExactly(session.getId());
            assertThat(isActive(session)).isFalse();
            assertThat(sessionRepository.revoke(session.getId(), session.getUserId())).isEmpty();
        }

        @Test
        @DisplayName("revokeOthers keeps one session, and revokeAllByUserId none")
        void revokesMany() {
            UUID userId = initUser().getId();
            SessionEntity kept = initSession(userId);
            SessionEntity first = initSession(userId);
            SessionEntity second = initSession(userId);
            SessionEntity ofAnotherUser = initSession(initUser().getId());

            assertThat(sessionRepository.revokeOthers(userId, kept.getId()))
                    .containsExactlyInAnyOrder(first.getId(), second.getId());
            assertThat(List.of(kept, ofAnotherUser)).allMatch(this::isActive);
            assertThat(List.of(first, second)).noneMatch(this::isActive);

            assertThat(sessionRepository.revokeAllByUserId(userId)).containsExactly(kept.getId());
            assertThat(isActive(kept)).isFalse();
            assertThat(isActive(ofAnotherUser)).isTrue();
        }

        @Test
        @DisplayName("revokeAllByDeviceId ends what is open on one device")
        void revokesOnDevice() {
            UUID userId = initUser().getId();
            UUID device = initDevice(userId);
            SessionEntity onDevice = sessionOn(userId, device);
            SessionEntity elsewhere = sessionOn(userId, initDevice(userId));
            SessionEntity unknown = initSession(userId);

            assertThat(sessionRepository.revokeAllByDeviceId(device)).containsExactly(onDevice.getId());

            assertThat(isActive(onDevice)).isFalse();
            assertThat(List.of(elsewhere, unknown)).allMatch(this::isActive);
            assertThat(sessionRepository.revokeAllByDeviceId(device)).isEmpty();
        }

        private SessionEntity sessionOn(UUID userId, UUID device) {
            SessionEntity session = createSampleSession(userId);
            session.setDeviceId(device);
            return sessionRepository.insert(session);
        }

        private UUID initDevice(UUID userId) {
            return recognizeDevice.execute(userId, new ClientInfo("203.0.113.9", "curl/8")).id();
        }
    }

    @Test
    @DisplayName("keeps who acts as the user apart: it is no place of the user, and ends with the operator")
    void operators() {
        UUID user = initUser().getId();
        UUID operator = initUser().getId();
        SessionEntity acting = createSampleSession(user);
        acting.setOperatorId(operator);
        acting.setOperatorReason("Ticket 4512");
        acting = sessionRepository.insert(acting);
        SessionEntity own = initSession(operator);

        assertThat(sessionRepository.findById(acting.getId())).get()
                .returns(operator, SessionEntity::getOperatorId)
                .returns("Ticket 4512", SessionEntity::getOperatorReason);
        assertThat(sessionRepository.findPlaces(user, OffsetDateTime.now().minusDays(1))).isEmpty();
        assertThat(sessionRepository.revokeAllByOperatorId(operator)).extracting(SessionEntity::getId)
                .containsExactly(acting.getId());
        assertThat(sessionRepository.findById(own.getId())).get().returns(false, SessionEntity::getIsRevoked);
    }
}
