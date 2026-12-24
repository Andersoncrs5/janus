package org.janus.modules.mfa.application.service.factor;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.janus.modules.mfa.domain.entity.MfaFactorEntity;
import org.janus.modules.mfa.port.out.MfaFactorRepository;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.List;

@ApplicationScoped
@RequiredArgsConstructor
public class SecondFactorActivation {

    private final MfaFactorRepository factors;
    private final RecoveryCodes recoveryCodes;
    private final Clock clock;

    /**
     * Enables the factor and gives the recovery codes, or does neither: without the codes, who loses the app loses the
     * account.
     */
    @Transactional
    public List<String> enable(MfaFactorEntity factor) {
        factor.setEnabledAt(OffsetDateTime.now(clock));
        factors.save(factor);
        return recoveryCodes.renew(factor.getUserId());
    }
}
