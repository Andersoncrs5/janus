package org.janus.modules.keys.application.service.key;

import org.janus.shared.domain.security.SecretCipherPort;
import org.janus.shared.infrastructure.properties.EncryptionProperties;
import org.janus.shared.infrastructure.properties.SigningKeyProperties;
import org.janus.shared.infrastructure.security.AesGcmSecretCipherAdapter;
import org.janus.support.ConfigMappings;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Map;

/**
 * Real keys for the tests. They are slow to create, so the tests share them.
 */
public final class KeySamples {

    private static final SigningKeyCodec CODEC = new SigningKeyCodec(cipher("encryption-key-that-tests-use-32"));

    private KeySamples() {
    }

    public static SigningKeyCodec codec() {
        return CODEC;
    }

    static SecretCipherPort cipher(String key) {
        return new AesGcmSecretCipherAdapter(ConfigMappings.of(EncryptionProperties.class, Map.of(
                "janus.security.encryption.key",
                Base64.getEncoder().encodeToString(key.getBytes(StandardCharsets.UTF_8)))));
    }

    public static SigningKeyProperties properties() {
        return properties(Map.of());
    }

    static SigningKeyProperties properties(Map<String, String> settings) {
        return ConfigMappings.of(SigningKeyProperties.class, settings);
    }
}
