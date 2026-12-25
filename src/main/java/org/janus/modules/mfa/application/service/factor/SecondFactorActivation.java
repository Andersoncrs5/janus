package org.janus.modules.mfa.application.service.factor;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Event;
import lombok.RequiredArgsConstructor;
import org.janus.modules.mfa.domain.entity.MfaFactorEntity;
import org.janus.modules.mfa.domain.event.SecondFactorEnabled;
import org.janus.modules.mfa.port.out.MfaFactorRepository;
import org.janus.shared.domain.event.DomainEvent;
import org.janus.shared.infrastructure.persistence.tx.ResultTransaction;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.List;

@ApplicationScoped
@RequiredArgsConstructor
public class SecondFactorActivation {

    private final MfaFactorRepository factors;
    private final RecoveryCodes recoveryCodes;
    private final Clock clock;
    private final Event<DomainEvent> events;

    /**
     * Enables the factor and gives the recovery codes, or does neither: without the codes, who loses the app loses the
     * account.
     */
    @ResultTransaction
    public List<String> enable(MfaFactorEntity factor) {
        factor.setEnabledAt(OffsetDateTime.now(clock));
        factors.save(factor);
        List<String> codes = recoveryCodes.renew(factor.getUserId());
        events.fire(new SecondFactorEnabled(factor.getUserId()));
        return codes;
    }
}
