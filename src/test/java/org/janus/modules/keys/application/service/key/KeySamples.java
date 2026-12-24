package org.janus.modules.keys.application.service.key;

import org.janus.shared.infrastructure.properties.SigningKeyProperties;
import org.janus.shared.infrastructure.security.AesGcmSecretCipherAdapter;
import org.janus.support.ConfigMappings;
import org.janus.support.TestKeys;

import java.util.Map;

/**
 * Real keys for the tests. They are slow to create, so the tests share them.
 */
public final class KeySamples {

    private static final SigningKeyCodec CODEC = new SigningKeyCodec(new AesGcmSecretCipherAdapter(TestKeys.of('a')));

    private KeySamples() {
    }

    public static SigningKeyCodec codec() {
        return CODEC;
    }

    public static SigningKeyProperties properties() {
        return properties(Map.of());
    }

    static SigningKeyProperties properties(Map<String, String> settings) {
        return ConfigMappings.of(SigningKeyProperties.class, settings);
    }
}
