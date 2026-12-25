package org.janus.modules.mfa.application.service.factor;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Event;
import lombok.RequiredArgsConstructor;
import org.janus.modules.mfa.domain.event.RecoveryCodeUsed;
import org.janus.modules.mfa.domain.recovery.RecoveryCode;
import org.janus.modules.mfa.port.out.RecoveryCodeRepository;
import org.janus.shared.domain.event.DomainEvent;
import org.janus.shared.infrastructure.persistence.tx.ResultTransaction;
import org.janus.shared.infrastructure.properties.MfaProperties;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;

/**
 * What lets a user in when they do not have the authenticator app with them.
 */
@ApplicationScoped
@RequiredArgsConstructor
public class RecoveryCodes {

    private final RecoveryCodeRepository repository;
    private final MfaProperties properties;
    private final Clock clock;
    private final Event<DomainEvent> events;

    /**
     * Gives new codes to the user. The ones they had do not work anymore, and these cannot be read again.
     */
    @ResultTransaction
    public List<String> renew(UUID userId) {
        List<RecoveryCode> codes =
                Stream.generate(RecoveryCode::generate).limit(properties.recoveryCodes()).toList();
        repository.deleteByUserId(userId);
        repository.insertAll(userId, codes.stream().map(RecoveryCode::hash).toList());
        return codes.stream().map(RecoveryCode::text).toList();
    }

    /**
     * @return whether the code is good. It does not work again.
     */
    @ResultTransaction
    public boolean use(UUID userId, String code) {
        boolean good = repository.use(userId, RecoveryCode.of(code).hash(), OffsetDateTime.now(clock));
        if (good) {
            events.fire(new RecoveryCodeUsed(userId));
        }
        return good;
    }

    public long countLeft(UUID userId) {
        return repository.countUnused(userId);
    }

    public void forget(UUID userId) {
        repository.deleteByUserId(userId);
    }
}
