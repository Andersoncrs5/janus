package org.janus.modules.passkey.domain.ceremony;

import java.nio.ByteBuffer;
import java.util.Base64;
import java.util.UUID;

/**
 * How the authenticators call a user. It tells nothing about them, because whoever finds the device may read it.
 */
public final class UserHandle {

    private UserHandle() {
    }

    public static String of(UUID userId) {
        byte[] bytes = ByteBuffer.allocate(16)
                .putLong(userId.getMostSignificantBits())
                .putLong(userId.getLeastSignificantBits())
                .array();
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
