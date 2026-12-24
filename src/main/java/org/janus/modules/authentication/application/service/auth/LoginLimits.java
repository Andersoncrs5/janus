package org.janus.modules.authentication.application.service.auth;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import org.janus.shared.domain.client.ClientInfo;
import org.janus.shared.domain.result.Result;
import org.janus.shared.domain.throttle.Backoff;
import org.janus.shared.domain.throttle.RateLimit;
import org.janus.shared.domain.throttle.Throttle;
import org.janus.shared.infrastructure.properties.LoginProperties;

import java.time.Duration;
import java.util.Optional;

/**
 * Slows down who guesses passwords: many for one account, or a few for many accounts from one address.
 */
@ApplicationScoped
public class LoginLimits {

    static final String ACCOUNT = "login-account";
    static final String ADDRESS = "login-address";

    private final Throttle throttle;
    private final Backoff accountPolicy;
    private final RateLimit addressPolicy;

    @Inject
    public LoginLimits(Throttle throttle, LoginProperties properties) {
        this.throttle = throttle;
        LoginProperties.Account account = properties.account();
        this.accountPolicy = new Backoff(
                account.freeAttempts(), account.firstDelay(), account.maxDelay(), account.forgetAfter());
        this.addressPolicy = new RateLimit(properties.address().limit(), properties.address().window());
    }

    /**
     * Counts a login as a mistake until {@link #succeeded} says that it was not.
     *
     * @return how long to wait, when it may not be tried now
     */
    public Optional<Duration> attempt(String email, ClientInfo client) {
        Optional<Duration> wait = throttle.attempt(ADDRESS, client.network(), addressPolicy);
        if (wait.isEmpty()) {
            wait = throttle.attempt(ACCOUNT, email, accountPolicy);
            // Nobody learned anything, and one blocked account must not block everybody at the same address
            wait.ifPresent(blocked -> throttle.refund(ADDRESS, client.network()));
        }
        return wait;
    }

    public static <T> Result<T> tooManyAttempts(Duration wait) {
        return Result.<T>tooManyRequests("Too many failed attempts. Try again later", wait)
                .withCode("too_many_attempts");
    }

    public void succeeded(String email, ClientInfo client) {
        throttle.clear(ACCOUNT, email);
        throttle.refund(ADDRESS, client.network());
    }
}
