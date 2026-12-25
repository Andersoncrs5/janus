package org.janus.modules.mfa.adapter.in.event;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;
import lombok.RequiredArgsConstructor;
import org.janus.modules.identity.domain.event.AccountClaimed;
import org.janus.modules.identity.domain.event.UserDeleted;
import org.janus.modules.mfa.port.in.factor.IManageSecondFactorUseCase;

/**
 * What the module does when something happens to a user. It runs in the transaction of who caused it.
 */
@ApplicationScoped
@RequiredArgsConstructor
public class MfaUserEvents {

    private final IManageSecondFactorUseCase secondFactor;

    void forget(@Observes UserDeleted event) {
        secondFactor.disable(event.userId());
    }

    /**
     * Whoever had the account before must not keep its owner out with a code that only they have.
     */
    void forget(@Observes AccountClaimed event) {
        secondFactor.disable(event.userId());
    }
}
