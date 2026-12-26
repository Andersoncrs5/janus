package org.janus.modules.keys.application.service.key;

import org.janus.modules.keys.domain.entity.SigningKeyEntity;
import org.janus.shared.infrastructure.properties.SigningKeyProperties;
import org.janus.shared.infrastructure.security.AesGcmSecretCipherAdapter;
import org.janus.support.ConfigMappings;
import org.janus.support.TestKeys;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.IntStream;

/**
 * Real keys for the tests.
 */
public final class KeySamples {

    private static final SigningKeyCodec CODEC = new SigningKeyCodec(new AesGcmSecretCipherAdapter(TestKeys.of('a')));

    private KeySamples() {
    }

    public static SigningKeyCodec codec() {
        return CODEC;
    }

    /**
     * RSA keys are slow to create, so this gives the same four again and again. For the tests that need keys that work,
     * and do not care where they come from.
     */
    public static SigningKeyCodec quickCodec() {
        return SharedKeys.CODEC;
    }

    public static SigningKeyProperties properties() {
        return properties(Map.of());
    }

    static SigningKeyProperties properties(Map<String, String> settings) {
        return ConfigMappings.of(SigningKeyProperties.class, settings);
    }

    private static final class SharedKeys extends SigningKeyCodec {

        static final SigningKeyCodec CODEC = new SharedKeys();

        private final List<SigningKeyEntity> keys = IntStream.range(0, 4).parallel()
                .mapToObj(i -> super.generate(OffsetDateTime.now()))
                .toList();
        private final AtomicInteger given = new AtomicInteger();

        private SharedKeys() {
            super(new AesGcmSecretCipherAdapter(TestKeys.of('a')));
        }

        @Override
        public SigningKeyEntity generate(OffsetDateTime activeFrom) {
            SigningKeyEntity key = keys.get(given.getAndIncrement() % keys.size());
            return SigningKeyEntity.builder()
                    .kid(key.getKid())
                    .algorithm(key.getAlgorithm())
                    .publicKey(key.getPublicKey())
                    .privateKey(key.getPrivateKey())
                    .activeFrom(activeFrom)
                    .build();
        }
    }
}
