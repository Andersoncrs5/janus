package org.janus.modules.audit.domain.chain;

import org.janus.shared.domain.security.SecretTokens;

/**
 * A record in its place. Its hash comes from what it says and from the hash of the one before it, so nobody can change,
 * add or remove one without changing the hashes of all that come after it.
 *
 * @param previous the place right before this one
 */
public record ChainedRecord(SignedRecord signed, ChainPlace previous, String hash) {

    public static ChainedRecord after(ChainPlace last, SignedRecord signed) {
        return new ChainedRecord(signed, last, hashOf(signed, last));
    }

    public ChainPlace place() {
        return new ChainPlace(previous.position() + 1, hash);
    }

    public boolean hasRightHash() {
        return hash.equals(hashOf(signed, previous));
    }

    private static String hashOf(SignedRecord signed, ChainPlace previous) {
        return SecretTokens.hash(AuditText.of(signed.record(), previous));
    }
}
