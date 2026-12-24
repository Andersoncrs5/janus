package org.janus.modules.mfa.application.service.factor;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import org.janus.modules.mfa.domain.entity.MfaFactorEntity;
import org.janus.modules.mfa.port.out.MfaFactorRepository;
import org.janus.shared.domain.result.Result;
import org.janus.shared.domain.throttle.Backoff;
import org.janus.shared.domain.throttle.Throttle;
import org.janus.shared.infrastructure.properties.BackoffProperties;
import org.janus.shared.infrastructure.properties.MfaProperties;

import java.time.Clock;
import java.time.Duration;
import java.util.Optional;
import java.util.OptionalLong;

/**
 * Checks the codes of the authenticator apps. Each one works once, and guessing gets slower and slower.
 */
@ApplicationScoped
public class AuthenticatorCodes {

    static final String ACTION = "mfa-code";

    private final MfaFactorRepository factors;
    private final AuthenticatorSecrets secrets;
    private final Throttle throttle;
    private final Backoff policy;
    private final Clock clock;

    @Inject
    public AuthenticatorCodes(MfaFactorRepository factors, AuthenticatorSecrets secrets, Throttle throttle,
                              MfaProperties properties, Clock clock) {
        this.factors = factors;
        this.secrets = secrets;
        this.throttle = throttle;
        this.policy = BackoffProperties.policyOf(properties.codes());
        this.clock = clock;
    }

    /**
     * It must not run in a transaction that a failure undoes: a wrong code has to count.
     */
    public Result<Void> check(MfaFactorEntity factor, String code) {
        String user = factor.getUserId().toString();
        Optional<Duration> wait = throttle.attempt(ACTION, user, policy);
        if (wait.isPresent()) {
            return Throttle.refusal(wait.get());
        }
        OptionalLong step = secrets.of(factor).stepOf(code, clock.instant());
        if (step.isEmpty() || !factors.useStep(factor.getId(), step.getAsLong())) {
            return Result.<Void>forbidden("The code is wrong or was already used").withCode("invalid_code");
        }
        factor.setLastUsedStep(step.getAsLong());
        throttle.clear(ACTION, user);
        return Result.ok();
    }
}
