package org.janus.shared.infrastructure.properties;

import io.smallrye.config.ConfigMapping;

import java.util.List;
import java.util.Optional;

@ConfigMapping(prefix = "janus.security.encryption")
public interface EncryptionProperties {

    /**
     * Key that encrypts the secrets of the database: 32 random bytes in base64.
     */
    String key();

    /**
     * Keys used before the current one. They only decrypt.
     */
    Optional<List<String>> previousKeys();
}
