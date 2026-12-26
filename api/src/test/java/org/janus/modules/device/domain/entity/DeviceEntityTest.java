package org.janus.modules.device.domain.entity;

import org.janus.modules.device.DeviceSamples;
import org.janus.shared.domain.client.DeviceMark;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.UUID;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.janus.modules.device.DeviceSamples.CHROME;
import static org.janus.modules.device.DeviceSamples.FIREFOX;
import static org.janus.modules.device.DeviceSamples.NOW;
import static org.janus.modules.device.DeviceSamples.TOKEN;
import static org.janus.modules.device.DeviceSamples.client;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;

@Tag("unit")
@DisplayName("DeviceEntity")
class DeviceEntityTest {

    private final DeviceEntity device = DeviceSamples.device(UUID.randomUUID());

    @Test
    @DisplayName("is trusted until the time is over")
    void trusted() {
        assertThat(device.isTrusted(NOW)).isFalse();

        device.trust(NOW.plusDays(30));

        assertThat(device.isTrusted(NOW)).isTrue();
        assertThat(device.isTrusted(NOW.plusDays(30).minusNanos(1))).isTrue();
        assertThat(device.isTrusted(NOW.plusDays(30))).isFalse();
    }

    @Test
    @DisplayName("is not suspicious anymore when the user says that it is theirs")
    void trustClearsSuspicion() {
        device.suspect(NOW);
        assertThat(device.isSuspicious()).isTrue();

        device.trust(NOW.plusDays(30));

        assertThat(device.isSuspicious()).isFalse();
    }

    @Test
    @DisplayName("loses the trust when it is suspicious or thrown out")
    void losesTrust() {
        device.trust(NOW.plusDays(30));
        device.suspect(NOW);
        assertThat(device).returns(null, DeviceEntity::getTrustedUntil).returns(NOW, DeviceEntity::getSuspiciousAt);

        device.trust(NOW.plusDays(30));
        device.revoke(NOW);
        assertThat(device)
                .returns(null, DeviceEntity::getTrustedUntil)
                .returns(NOW, DeviceEntity::getRevokedAt)
                .returns(true, DeviceEntity::isRevoked);
    }

    static Stream<Arguments> fingerprints() {
        return Stream.of(
                argumentSet("nobody ever said one", null, null, true),
                argumentSet("it says one now", null, "f1", true),
                argumentSet("it is the same", "f1", "f1", true),
                argumentSet("it is another one", "f1", "f2", false),
                argumentSet("it does not say it anymore", "f1", null, false));
    }

    @ParameterizedTest
    @MethodSource("fingerprints")
    @DisplayName("looks the same or not when ")
    void fingerprint(String before, String now, boolean same) {
        device.see(client(CHROME, TOKEN, before), NOW);

        assertThat(device.looksLike(client(CHROME, TOKEN, now))).isEqualTo(same);
    }

    @Test
    @DisplayName("is another one when another program has its token")
    void program() {
        assertThat(device.couldBe(client(CHROME.replace("143", "150"), TOKEN, null))).isTrue();
        assertThat(device.couldBe(client(FIREFOX, TOKEN, null))).isFalse();
    }

    @Test
    @DisplayName("remembers where and how it was the last time")
    void seen() {
        device.see(client(FIREFOX, TOKEN, "f1"), NOW);

        assertThat(device)
                .returns("203.0.113.9", DeviceEntity::getIpAddress)
                .returns(FIREFOX, DeviceEntity::getUserAgent)
                .returns(DeviceMark.of(null, "f1").fingerprintHash(), DeviceEntity::getFingerprintHash)
                .returns(NOW, DeviceEntity::getLastSeenAt);
    }
}
