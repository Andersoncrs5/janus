package org.janus.modules.keys.application.service.key;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Event;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.janus.modules.keys.domain.entity.SigningKeyEntity;
import org.janus.modules.keys.domain.event.SigningKeyCreated;
import org.janus.modules.keys.domain.event.SigningKeyRevoked;
import org.janus.modules.keys.port.in.key.IManageSigningKeysUseCase;
import org.janus.modules.keys.port.out.SigningKeyRepository;
import org.janus.shared.domain.event.DomainEvent;
import org.janus.shared.domain.result.Result;
import org.janus.shared.infrastructure.persistence.tx.AdvisoryLock;
import org.janus.shared.infrastructure.persistence.tx.ResultTransaction;
import org.janus.shared.infrastructure.properties.SigningKeyProperties;

import java.time.Clock;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.List;

@Slf4j
@ApplicationScoped
@RequiredArgsConstructor
public class ManageSigningKeysUseCase implements IManageSigningKeysUseCase {

    private static final String LOCK = "janus.signing-keys";

    private final AdvisoryLock lock;
    private final SigningKeyRepository repository;
    private final SigningKeyCodec codec;
    private final SigningKeyProperties properties;
    private final Event<DomainEvent> events;
    private final Clock clock;

    @Override
    @Transactional
    public void ensure() {
        lock.acquire(LOCK);
        List<SigningKeyEntity> published = repository.findPublished();
        published.forEach(codec::read);
        if (nothingSigns(published)) {
            create(now());
        }
    }

    @Override
    @ResultTransaction
    public Result<SigningKeyEntity> rotate() {
        lock.acquire(LOCK);
        OffsetDateTime now = now();
        for (SigningKeyEntity key : repository.findPublished()) {
            if (key.getActiveFrom().isAfter(now)) {
                return Result.conflict("There is already a new key, which starts to sign at " + key.getActiveFrom());
            }
        }
        SigningKeyEntity key = create(now.plus(properties.publishAhead()));
        repository.expireOthers(key.getKid(), key.getActiveFrom().plus(properties.keepFor()));
        return Result.created(key);
    }

    @Override
    @Transactional
    public boolean rotateWhenDue() {
        Duration maximumAge = properties.rotateEvery().orElse(null);
        if (maximumAge == null) {
            return false;
        }

        lock.acquire(LOCK);
        OffsetDateTime oldest = now().minus(maximumAge);
        boolean isDue = repository.findPublished().stream().allMatch(key -> key.getActiveFrom().isBefore(oldest));
        if (isDue) {
            rotate();
        }
        return isDue;
    }

    @Override
    @ResultTransaction
    public Result<Void> revoke(String kid) {
        lock.acquire(LOCK);
        SigningKeyEntity key = repository.findByKid(kid).orElse(null);
        if (key == null) {
            return Result.notFound("Signing key not found");
        }
        if (key.getRevokedAt() != null) {
            return Result.conflict("The signing key is already revoked");
        }
        key.setRevokedAt(now());
        repository.save(key);
        events.fire(new SigningKeyRevoked(kid));
        log.warn("Signing key {} revoked: the tokens that it signed are not valid anymore", kid);
        if (nothingSigns(repository.findPublished())) {
            create(now());
        }
        return Result.noContent();
    }

    private boolean nothingSigns(List<SigningKeyEntity> published) {
        OffsetDateTime now = now();
        return published.stream().allMatch(key -> key.getActiveFrom().isAfter(now));
    }

    private SigningKeyEntity create(OffsetDateTime activeFrom) {
        SigningKeyEntity key = repository.insert(codec.generate(activeFrom));
        events.fire(new SigningKeyCreated(key.getKid()));
        log.info("Signing key {} created: it signs from {}", key.getKid(), activeFrom);
        return key;
    }

    private OffsetDateTime now() {
        return OffsetDateTime.now(clock);
    }
}
