package org.janus.modules.audit.domain.chain;

import jakarta.annotation.Nullable;

/**
 * A place in the chain of the records.
 *
 * @param position counts from one, without gaps
 * @param hash     of the record that is there, which the next one has to repeat
 */
public record ChainPlace(long position, @Nullable String hash) {

    /**
     * Before the first record.
     */
    public static final ChainPlace START = new ChainPlace(0, null);
}
