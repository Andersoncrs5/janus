package org.janus.modules.reliability.port.out;

import org.janus.modules.reliability.domain.idempotency.IdempotencyRecord;
import org.janus.modules.reliability.domain.idempotency.IdempotentRequest;

import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;

public interface IdempotencyKeyRepository {

    /**
     * Takes the key for a request, unless another one has it and did not expire.
     *
     * @return the identifier of the reservation
     */
    Optional<UUID> reserve(IdempotentRequest request, OffsetDateTime expiresAt);

    Optional<IdempotencyRecord> find(IdempotentRequest request);

    /**
     * Stores the answer, if the reservation still stands.
     */
    void complete(UUID reservation, String response, OffsetDateTime expiresAt);

    void delete(UUID reservation);
}
