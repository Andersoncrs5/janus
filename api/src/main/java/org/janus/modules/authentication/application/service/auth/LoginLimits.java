package org.janus.modules.authentication.application.service.auth;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;
import jakarta.inject.Inject;
import org.janus.modules.identity.domain.event.PasswordChanged;
import org.janus.modules.identity.port.in.user.IFindUserByIdUseCase;
import org.janus.shared.domain.client.ClientInfo;
import org.janus.shared.domain.exception.UnavailableException;
import org.janus.shared.domain.throttle.Backoff;
import org.janus.shared.domain.throttle.RateLimit;
import org.janus.shared.domain.throttle.Throttle;
import org.janus.shared.infrastructure.properties.BackoffProperties;
import org.janus.shared.infrastructure.properties.LoginProperties;
import org.janus.shared.infrastructure.properties.RateLimitProperties;

import java.time.Duration;
import java.util.Optional;
import java.util.function.BooleanSupplier;

/**
 * Slows down who guesses passwords: many for one account, or a few for many accounts from one address.
 */
@ApplicationScoped
public class LoginLimits {

    static final String ACCOUNT = "login-account";
    static final String ADDRESS = "login-address";

    private final Throttle throttle;
    private final IFindUserByIdUseCase findUserById;
    private final Backoff accountPolicy;
    private final RateLimit addressPolicy;

    @Inject
    public LoginLimits(Throttle throttle, IFindUserByIdUseCase findUserById, LoginProperties properties) {
        this.throttle = throttle;
        this.findUserById = findUserById;
        this.accountPolicy = BackoffProperties.policyOf(properties.account());
        this.addressPolicy = RateLimitProperties.policyOf(properties.address());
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

    /**
     * Takes the attempt back when nobody could tell whether the password is right.
     */
    public boolean check(String email, ClientInfo client, BooleanSupplier password) {
        try {
            return password.getAsBoolean();
        } catch (UnavailableException problem) {
            throttle.refund(ACCOUNT, email);
            throttle.refund(ADDRESS, client.network());
            throw problem;
        }
    }

    public void succeeded(String email, ClientInfo client) {
        throttle.clear(ACCOUNT, email);
        throttle.refund(ADDRESS, client.network());
    }

    /**
     * Nobody guessed the new password yet.
     */
    void forget(@Observes PasswordChanged event) {
        findUserById.execute(event.userId()).onSuccess(user -> throttle.clear(ACCOUNT, user.getEmail()));
    }
}
