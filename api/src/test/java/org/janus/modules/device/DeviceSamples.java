package org.janus.modules.device;

import org.janus.modules.device.domain.entity.DeviceEntity;
import org.janus.modules.device.domain.recognition.DevicePlatform;
import org.janus.shared.domain.client.ClientInfo;
import org.janus.shared.domain.client.DeviceMark;
import org.janus.shared.domain.security.SecretTokens;
import org.janus.support.TestClock;

import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * Devices for the tests.
 */
public final class DeviceSamples {

    public static final String CHROME = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) Chrome/143.0.0.0 Safari/537.36";
    public static final String FIREFOX = "Mozilla/5.0 (X11; Linux x86_64; rv:146.0) Gecko/20100101 Firefox/146.0";
    public static final String TOKEN = SecretTokens.generate();
    public static final OffsetDateTime NOW = new TestClock().now();

    private DeviceSamples() {
    }

    public static ClientInfo client(String userAgent, String token, String fingerprint) {
        return new ClientInfo("203.0.113.9", userAgent, DeviceMark.of(token, fingerprint));
    }

    /**
     * @return a device of the user as it is after the first login, with {@link #TOKEN} and {@link #CHROME}
     */
    public static DeviceEntity device(UUID userId) {
        return DeviceEntity.builder()
                .id(UUID.randomUUID())
                .userId(userId)
                .name("Chrome on Windows")
                .platform(DevicePlatform.WEB)
                .tokenHash(SecretTokens.hash(TOKEN))
                .ipAddress("198.51.100.7")
                .userAgent(CHROME)
                .lastSeenAt(NOW.minusDays(3))
                .createdAt(NOW.minusDays(9))
                .build();
    }
}
