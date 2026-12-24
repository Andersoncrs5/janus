package org.janus.modules.reliability.domain.idempotency;

import java.util.UUID;

/**
 * What to do with a request.
 */
public sealed interface Idempotency {

    /**
     * Nobody ran it yet: go on, and say how it ended.
     */
    record First(UUID reservation) implements Idempotency {
    }

    /**
     * It already ran: give the same answer.
     */
    record Repeated(StoredResponse response) implements Idempotency {
    }
}
