package org.janus.modules.keys.domain.key;

import java.security.PrivateKey;
import java.security.PublicKey;
import java.time.OffsetDateTime;

/**
 * A key pair ready to be used.
 *
 * @param activeFrom when it starts to sign
 * @param expiresAt  until when it verifies tokens, or null while no other key took its place
 */
public record SigningKey(
        String kid,
        PublicKey publicKey,
        PrivateKey privateKey,
        OffsetDateTime activeFrom,
        OffsetDateTime expiresAt
) {

    public boolean signsAt(OffsetDateTime moment) {
        return !activeFrom.isAfter(moment);
    }

    public boolean verifiesAt(OffsetDateTime moment) {
        return expiresAt == null || expiresAt.isAfter(moment);
    }

    /**
     * Java prints the numbers of a private key.
     */
    @Override
    public String toString() {
        return "SigningKey[" + kid + "]";
    }
}
