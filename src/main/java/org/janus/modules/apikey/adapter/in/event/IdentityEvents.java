package org.janus.modules.apikey.adapter.in.event;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;
import lombok.RequiredArgsConstructor;
import org.janus.modules.apikey.port.in.key.IManageApiKeysUseCase;
import org.janus.modules.identity.domain.event.AccountClaimed;
import org.janus.modules.identity.domain.event.UserDeleted;

/**
 * What happens to the keys when something happens to their user. A user who is not active keeps them, but they do not
 * work until the user is active again.
 */
@ApplicationScoped
@RequiredArgsConstructor
public class IdentityEvents {

    private final IManageApiKeysUseCase apiKeys;

    void revokeKeys(@Observes UserDeleted event) {
        apiKeys.revokeAll(event.userId());
    }

    void revokeKeys(@Observes AccountClaimed event) {
        apiKeys.revokeAll(event.userId());
    }
}
