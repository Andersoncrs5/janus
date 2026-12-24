package org.janus.support;

import org.janus.shared.infrastructure.properties.EncryptionProperties;
import org.janus.shared.infrastructure.security.EncryptionKeys;

import java.util.Base64;
import java.util.HashMap;
import java.util.Map;

import static java.nio.charset.StandardCharsets.US_ASCII;

/**
 * Keys for the tests that encrypt or sign for real.
 */
public final class TestKeys {

    private static final String PREFIX = "janus.security.encryption.";

    private TestKeys() {
    }

    /**
     * @param letter makes a key that is different from the ones of other letters
     */
    public static String base64(char letter) {
        return Base64.getEncoder().encodeToString(String.valueOf(letter).repeat(32).getBytes(US_ASCII));
    }

    public static EncryptionKeys of(char current, char... previous) {
        Map<String, String> settings = new HashMap<>();
        settings.put(PREFIX + "key", base64(current));
        for (int i = 0; i < previous.length; i++) {
            settings.put(PREFIX + "previous-keys[" + i + "]", base64(previous[i]));
        }
        return of(settings);
    }

    public static EncryptionKeys withKey(String base64) {
        return of(Map.of(PREFIX + "key", base64));
    }

    private static EncryptionKeys of(Map<String, String> settings) {
        return new EncryptionKeys(ConfigMappings.of(EncryptionProperties.class, settings));
    }
}
