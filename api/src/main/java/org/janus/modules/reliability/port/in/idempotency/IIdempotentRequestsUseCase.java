package org.janus.modules.reliability.port.in.idempotency;

import org.janus.modules.reliability.domain.idempotency.Idempotency;
import org.janus.modules.reliability.domain.idempotency.IdempotentRequest;
import org.janus.modules.reliability.domain.idempotency.StoredResponse;
import org.janus.shared.domain.result.Result;

import java.util.UUID;

public interface IIdempotentRequestsUseCase {

    /**
     * Decides what to do with a request, before it runs.
     */
    Result<Idempotency> begin(IdempotentRequest request);

    /**
     * Keeps the answer for the repetitions of the request.
     */
    void complete(IdempotentRequest request, UUID reservation, StoredResponse response);

    /**
     * Frees the key of a request that changed nothing, so that it can be tried again.
     */
    void abandon(UUID reservation);
}
