package org.janus.modules.reliability.application.service.idempotency;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.janus.modules.reliability.domain.idempotency.Idempotency;
import org.janus.modules.reliability.domain.idempotency.IdempotencyRecord;
import org.janus.modules.reliability.domain.idempotency.IdempotentRequest;
import org.janus.modules.reliability.domain.idempotency.StoredResponse;
import org.janus.modules.reliability.port.in.idempotency.IIdempotentRequestsUseCase;
import org.janus.modules.reliability.port.out.IdempotencyKeyRepository;
import org.janus.shared.domain.result.Result;
import org.janus.shared.domain.security.SecretCipherPort;
import org.janus.shared.infrastructure.json.JsonCodec;
import org.janus.shared.infrastructure.persistence.tx.ResultTransaction;
import org.janus.shared.infrastructure.properties.IdempotencyProperties;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;

@ApplicationScoped
@RequiredArgsConstructor
public class IdempotentRequestsUseCase implements IIdempotentRequestsUseCase {

    private final IdempotencyKeyRepository repository;
    private final SecretCipherPort cipher;
    private final JsonCodec json;
    private final IdempotencyProperties properties;
    private final Clock clock;

    /**
     * A body may have a password in it, and a digest would let who reads the table guess it fast. That is why the
     * fingerprint is stored encrypted.
     */
    @Override
    @ResultTransaction
    public Result<Idempotency> begin(IdempotentRequest request) {
        String fingerprint = cipher.encrypt(request.fingerprint(), purposeOf(request));
        Optional<UUID> reservation =
                repository.reserve(request.withFingerprint(fingerprint), now().plus(properties.timeout()));
        if (reservation.isPresent()) {
            return Result.ok(new Idempotency.First(reservation.get()));
        }
        IdempotencyRecord first = repository.find(request).orElse(null);
        if (first != null && !cipher.decrypt(first.fingerprint(), purposeOf(request)).equals(request.fingerprint())) {
            return Result.<Idempotency>failure("This Idempotency-Key was already used for another request", 422)
                    .withCode("idempotency_key_reused");
        }
        if (first == null || first.response() == null) {
            return Result.<Idempotency>conflict("The first request with this Idempotency-Key is still running")
                    .withCode("idempotency_key_in_use");
        }
        return Result.ok(new Idempotency.Repeated(json.read(
                cipher.decrypt(first.response(), purposeOf(request)), StoredResponse.class)));
    }

    @Override
    @Transactional
    public void complete(IdempotentRequest request, UUID reservation, StoredResponse response) {
        repository.complete(reservation, cipher.encrypt(json.write(response), purposeOf(request)),
                now().plus(properties.retention()));
    }

    @Override
    @Transactional
    public void abandon(UUID reservation) {
        repository.delete(reservation);
    }

    private static String purposeOf(IdempotentRequest request) {
        return "idempotency:" + request.key();
    }

    private OffsetDateTime now() {
        return OffsetDateTime.now(clock);
    }
}
