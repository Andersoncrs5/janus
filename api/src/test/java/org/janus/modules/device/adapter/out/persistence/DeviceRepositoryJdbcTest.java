package org.janus.modules.device.adapter.out.persistence;

import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import org.assertj.core.api.recursive.comparison.RecursiveComparisonConfiguration;
import org.janus.modules.authentication.domain.entity.SessionEntity;
import org.janus.modules.device.DeviceSamples;
import org.janus.modules.device.application.dto.DeviceColumn;
import org.janus.modules.device.application.dto.DeviceFilterDTO;
import org.janus.modules.device.application.dto.UserDeviceFilterDTO;
import org.janus.modules.device.domain.entity.DeviceEntity;
import org.janus.modules.device.domain.recognition.DevicePlatform;
import org.janus.modules.device.port.out.DeviceRepository;
import org.janus.shared.domain.exception.DataIntegrityViolationException;
import org.janus.shared.domain.page.Page;
import org.janus.shared.domain.security.SecretTokens;
import org.janus.shared.infrastructure.persistence.jdbc.JdbcExecutor;
import org.janus.shared.infrastructure.persistence.query.SqlStatement;
import org.janus.support.BaseTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;

import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;

@QuarkusTest
@Tag("integration")
@DisplayName("DeviceRepositoryJdbc")
class DeviceRepositoryJdbcTest extends BaseTest {

    private static final OffsetDateTime TODAY = OffsetDateTime.now().truncatedTo(ChronoUnit.MICROS);

    @Inject
    DeviceRepository repository;

    @Inject
    JdbcExecutor jdbc;

    private UUID user;

    @BeforeEach
    void setUp() {
        user = initUser().getId();
    }

    private DeviceEntity stored(UUID owner, Consumer<DeviceEntity> change) {
        DeviceEntity device = DeviceSamples.device(owner);
        device.setId(null);
        device.setCreatedAt(null);
        device.setTokenHash(SecretTokens.hash(SecretTokens.generate()));
        device.setLastSeenAt(TODAY);
        change.accept(device);
        return repository.insert(device);
    }

    private DeviceEntity stored(Consumer<DeviceEntity> change) {
        return stored(user, change);
    }

    private static List<UUID> idsIn(Page<DeviceEntity> page) {
        return page.getContent().stream().map(DeviceEntity::getId).toList();
    }

    @Test
    @DisplayName("keeps everything about a device")
    void keepsEverything() {
        DeviceEntity device = stored(it -> {
            it.see(DeviceSamples.client(DeviceSamples.FIREFOX, null, "f1"), TODAY);
            it.trust(TODAY.plusDays(30));
            it.setSuspiciousAt(TODAY.minusDays(1));
        });

        assertThat(repository.findById(device.getId())).get()
                .usingRecursiveComparison(RecursiveComparisonConfiguration.builder()
                        .withEqualsForType(OffsetDateTime::isEqual, OffsetDateTime.class).build())
                .isEqualTo(device);
    }

    @Test
    @DisplayName("knows a device by its token, for each user of the same browser")
    void byToken() {
        UUID other = initUser().getId();
        DeviceEntity mine = stored(it -> { });
        DeviceEntity theirs = stored(other, it -> it.setTokenHash(mine.getTokenHash()));

        assertThat(repository.findByToken(user, mine.getTokenHash())).contains(mine);
        assertThat(repository.findByTokenForUpdate(other, mine.getTokenHash())).contains(theirs);
        assertThat(repository.findByToken(user, "unknown")).isEmpty();
        assertThat(repository.existsByToken(mine.getTokenHash())).isTrue();
        assertThat(repository.existsByToken("unknown")).isFalse();
    }

    @Test
    @DisplayName("knows whose a device is")
    void own() {
        DeviceEntity device = stored(it -> { });
        UUID stranger = initUser().getId();

        assertThat(repository.findOwn(user, device.getId())).contains(device);
        assertThat(repository.findOwnForUpdate(user, device.getId())).contains(device);
        assertThat(repository.findOwn(stranger, device.getId())).isEmpty();
        assertThat(repository.findOwnForUpdate(stranger, device.getId())).isEmpty();
    }

    @Test
    @DisplayName("has a token once for each user")
    void uniqueToken() {
        DeviceEntity device = stored(it -> { });

        assertThatThrownBy(() -> stored(it -> it.setTokenHash(device.getTokenHash())))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    @DisplayName("records the last use, and never an earlier one")
    void recordsUse() {
        DeviceEntity device = stored(it -> { });

        repository.recordUse(device.getId(), "203.0.113.77", TODAY.plusHours(1));
        repository.recordUse(device.getId(), "203.0.113.88", TODAY.plusMinutes(1));

        assertThat(repository.findById(device.getId())).get()
                .returns("203.0.113.77", DeviceEntity::getIpAddress)
                .satisfies(seen -> assertThat(seen.getLastSeenAt()).isEqualTo(TODAY.plusHours(1)));
    }

    @Test
    @DisplayName("ends the trust in the devices of one user, and says in which ones there was any")
    void endsTrust() {
        DeviceEntity trusted = stored(it -> it.trust(TODAY.plusDays(1)));
        stored(it -> it.trust(TODAY.minusDays(1)));
        stored(it -> { });
        DeviceEntity ofAnother = stored(initUser().getId(), it -> it.trust(TODAY.plusDays(1)));

        assertThat(repository.endTrust(user, TODAY)).containsExactly(trusted.getId());

        assertThat(repository.findById(trusted.getId())).get().returns(null, DeviceEntity::getTrustedUntil);
        assertThat(repository.findById(ofAnother.getId()).orElseThrow().getTrustedUntil()).isNotNull();
    }

    @Test
    @DisplayName("forgets the devices that nobody used for the longest time")
    void deletesLeastSeen() {
        DeviceEntity oldest = stored(it -> it.setLastSeenAt(TODAY.minusDays(3)));
        DeviceEntity older = stored(it -> it.setLastSeenAt(TODAY.minusDays(2)));
        DeviceEntity newest = stored(it -> { });
        DeviceEntity ofAnother = stored(initUser().getId(), it -> it.setLastSeenAt(TODAY.minusDays(9)));

        repository.deleteLeastSeen(user, 2);

        assertThat(repository.existsById(oldest.getId())).isFalse();
        assertThat(List.of(older, newest, ofAnother)).allMatch(device -> repository.existsById(device.getId()));
    }

    @Test
    @DisplayName("leaves a session behind that does not know its device anymore")
    void sessionStays() {
        DeviceEntity device = stored(it -> { });
        SessionEntity session = createSampleSession(user);
        session.setDeviceId(device.getId());
        UUID id = sessionRepository.insert(session).getId();
        assertThat(sessionRepository.findById(id)).get().returns(device.getId(), SessionEntity::getDeviceId);

        repository.deleteByUserId(user);

        assertThat(repository.existsById(device.getId())).isFalse();
        assertThat(sessionRepository.findById(id)).get().returns(null, SessionEntity::getDeviceId);
    }

    @Nested
    @DisplayName("Finds the devices")
    class Finds {

        static Stream<Arguments> filters() {
            return Stream.of(
                    argumentSet("trusted right now", (Consumer<DeviceFilterDTO>) it -> it.setIsTrusted(true), "trusted"),
                    argumentSet("thrown out", (Consumer<DeviceFilterDTO>) it -> it.setIsRevoked(true), "revoked"),
                    argumentSet("suspicious", (Consumer<DeviceFilterDTO>) it -> it.setIsSuspicious(true), "suspicious"),
                    argumentSet("of a platform",
                            (Consumer<DeviceFilterDTO>) it -> it.setPlatform(DevicePlatform.ANDROID), "phone"),
                    argumentSet("with a name", (Consumer<DeviceFilterDTO>) it -> it.setName("PHO"), "phone"),
                    argumentSet("at an address", (Consumer<DeviceFilterDTO>) it -> it.setIpAddress("192.0.2"), "phone"),
                    argumentSet("with a program", (Consumer<DeviceFilterDTO>) it -> it.setUserAgent("okhttp"), "phone"),
                    argumentSet("not seen for long",
                            (Consumer<DeviceFilterDTO>) it -> it.setLastSeenAtMax(TODAY.minusDays(1)), "revoked"),
                    argumentSet("seen lately, trusted never and not suspicious", (Consumer<DeviceFilterDTO>) it -> {
                        it.setLastSeenAtMin(TODAY);
                        it.setIsTrusted(false);
                        it.setIsSuspicious(false);
                        it.setIsRevoked(false);
                    }, "phone"));
        }

        @ParameterizedTest
        @MethodSource("filters")
        @DisplayName("that are ")
        void filters(Consumer<DeviceFilterDTO> wanted, String expected) {
            Map<String, UUID> devices = Map.of(
                    "trusted", stored(it -> it.trust(TODAY.plusDays(1))).getId(),
                    "suspicious", stored(it -> it.suspect(TODAY)).getId(),
                    "revoked", stored(it -> {
                        it.revoke(TODAY);
                        it.setLastSeenAt(TODAY.minusDays(1));
                    }).getId(),
                    "phone", stored(it -> {
                        it.setName("My phone");
                        it.setPlatform(DevicePlatform.ANDROID);
                        it.setUserAgent("okhttp/5.3.0");
                        it.setIpAddress("192.0.2.1");
                        it.setTrustedUntil(TODAY.minusDays(1));
                    }).getId());
            DeviceFilterDTO filter = new DeviceFilterDTO();
            wanted.accept(filter);

            assertThat(idsIn(repository.findAll(user, filter))).containsExactly(devices.get(expected));
        }

        @Test
        @DisplayName("of one user, or of everybody")
        void ofUser() {
            UUID other = initUser().getId();
            UUID mine = stored(it -> { }).getId();
            UUID theirs = stored(other, it -> { }).getId();
            UserDeviceFilterDTO ofOther = new UserDeviceFilterDTO();
            ofOther.setUserId(other);
            UserDeviceFilterDTO ofAll = new UserDeviceFilterDTO();
            ofAll.setSize(100);

            assertThat(idsIn(repository.findAll(user, new DeviceFilterDTO()))).containsExactly(mine);
            assertThat(idsIn(repository.findAll(ofOther))).containsExactly(theirs);
            assertThat(idsIn(repository.findAll(ofAll))).contains(mine, theirs);
        }

        @ParameterizedTest
        @EnumSource(DeviceColumn.class)
        @DisplayName("sorted by ")
        void sorted(DeviceColumn column) {
            stored(it -> { });
            stored(it -> it.setName("Another"));

            DeviceFilterDTO filter = new DeviceFilterDTO();
            filter.setOrders(List.of(column.getValue()));

            assertThat(repository.findAll(user, filter).getContent()).hasSize(2);
        }
    }

    @Test
    @DisplayName("waits for nobody to record a use, so that a login and a refresh never wait for each other")
    void skipsLocked() {
        assertThat(jdbc.list(new SqlStatement(
                "EXPLAIN SELECT id FROM devices WHERE id = ? AND last_seen_at < ? FOR UPDATE SKIP LOCKED",
                List.of(UUID.randomUUID(), TODAY)), rs -> rs.getString(1)))
                .first().asString().contains("LockRows");
    }
}
