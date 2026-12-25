package org.janus.modules.social.adapter.in.event;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;
import lombok.RequiredArgsConstructor;
import org.janus.modules.identity.domain.event.AccountClaimed;
import org.janus.modules.identity.domain.event.UserDeleted;
import org.janus.modules.social.port.in.login.IManageSocialLoginsUseCase;

/**
 * What the module does when something happens to a user. It runs in the transaction of who caused it.
 */
@ApplicationScoped
@RequiredArgsConstructor
public class SocialUserEvents {

    private final IManageSocialLoginsUseCase socialLogins;

    /**
     * The person may register again, with the same account at the provider.
     */
    void forget(@Observes UserDeleted event) {
        socialLogins.removeAll(event.userId());
    }

    void forget(@Observes AccountClaimed event) {
        socialLogins.removeAll(event.userId());
    }
}
