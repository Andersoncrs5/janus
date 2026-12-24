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
import java.util.regex.Pattern;

/**
 * Checks the codes of the second factor, from the authenticator app or among the recovery codes. Each one works once,
 * and guessing gets slower and slower.
 */
@ApplicationScoped
public class SecondFactorCodes {

    static final String ACTION = "mfa-code";

    private static final Pattern APP_CODE = Pattern.compile("\\d{6}");

    private final MfaFactorRepository factors;
    private final AuthenticatorSecrets secrets;
    private final RecoveryCodes recoveryCodes;
    private final Throttle throttle;
    private final Backoff policy;
    private final Clock clock;

    @Inject
    public SecondFactorCodes(MfaFactorRepository factors, AuthenticatorSecrets secrets, RecoveryCodes recoveryCodes,
                             Throttle throttle, MfaProperties properties, Clock clock) {
        this.factors = factors;
        this.secrets = secrets;
        this.recoveryCodes = recoveryCodes;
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
        if (!use(factor, code)) {
            return Result.<Void>forbidden("The code is wrong or was already used").withCode("invalid_code");
        }
        throttle.clear(ACTION, user);
        return Result.ok();
    }

    private boolean use(MfaFactorEntity factor, String code) {
        return APP_CODE.matcher(code).matches()
                ? useAppCode(factor, code)
                : recoveryCodes.use(factor.getUserId(), code);
    }

    private boolean useAppCode(MfaFactorEntity factor, String code) {
        OptionalLong step = secrets.of(factor).stepOf(code, clock.instant());
        if (step.isEmpty() || !factors.useStep(factor.getId(), step.getAsLong())) {
            return false;
        }
        factor.setLastUsedStep(step.getAsLong());
        return true;
    }
}
