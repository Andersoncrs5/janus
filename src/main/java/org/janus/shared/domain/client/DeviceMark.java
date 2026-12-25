package org.janus.shared.domain.client;

import jakarta.annotation.Nullable;
import org.janus.shared.domain.security.SecretTokens;

/**
 * What tells a device apart from others. Whoever has the token can say that they are the device, so only the hashes get
 * in here.
 *
 * @param tokenHash       of the secret that Janus gave to the device at the first login, {@code null} when it has none
 * @param fingerprintHash of what the client knows about its device, {@code null} when it says nothing
 */
public record DeviceMark(@Nullable String tokenHash, @Nullable String fingerprintHash) {

    public static final DeviceMark NONE = new DeviceMark(null, null);

    public static DeviceMark of(@Nullable String token, @Nullable String fingerprint) {
        return new DeviceMark(hash(token), hash(fingerprint));
    }

    @Nullable
    private static String hash(@Nullable String text) {
        return text == null || text.isBlank() ? null : SecretTokens.hash(text.strip());
    }
}
