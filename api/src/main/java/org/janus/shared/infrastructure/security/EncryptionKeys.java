package org.janus.shared.infrastructure.security;

import jakarta.enterprise.context.ApplicationScoped;
import org.janus.shared.domain.security.SecretTokens;
import org.janus.shared.infrastructure.properties.EncryptionProperties;

import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * The keys that protect the secrets of the application. Each one has an id, so that the current key can be replaced
 * while what the previous ones protect can still be read.
 */
@ApplicationScoped
public class EncryptionKeys {

    private static final int BYTES = 32;

    private final Key current;
    private final Map<String, Key> keys = new HashMap<>();

    public EncryptionKeys(EncryptionProperties properties) {
        properties.previousKeys().orElse(List.of()).stream()
                .map(key -> decode(key, "janus.security.encryption.previous-keys"))
                .forEach(key -> keys.put(key.id(), key));
        this.current = decode(properties.key(), "janus.security.encryption.key");
        keys.put(current.id(), current);
    }

    private static Key decode(String base64, String property) {
        byte[] bytes = bytesOf(base64);
        if (bytes.length != BYTES) {
            throw new IllegalStateException(property + " must be 32 bytes in base64 (openssl rand -base64 32)");
        }
        return new Key(SecretTokens.hash(base64).substring(0, 8), bytes);
    }

    private static byte[] bytesOf(String base64) {
        try {
            return Base64.getDecoder().decode(base64.strip());
        } catch (IllegalArgumentException e) {
            return new byte[0];
        }
    }

    public Key current() {
        return current;
    }

    public Optional<Key> find(String id) {
        return Optional.ofNullable(keys.get(id));
    }

    /**
     * @param id says which key was used, and nothing about the key itself
     */
    public record Key(String id, byte[] bytes) {
    }
}
