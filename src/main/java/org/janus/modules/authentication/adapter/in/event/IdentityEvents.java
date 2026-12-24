package org.janus.modules.authentication.adapter.in.event;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;
import lombok.RequiredArgsConstructor;
import org.janus.modules.authentication.port.in.session.IRevokeAllUserAccessUseCase;
import org.janus.modules.identity.domain.event.UserDeactivated;

/**
 * What the module does when something happens to a user. It runs in the transaction of who caused it.
 */
@ApplicationScoped
@RequiredArgsConstructor
public class IdentityEvents {

    private final IRevokeAllUserAccessUseCase revokeAllUserAccess;

    void endAccess(@Observes UserDeactivated event) {
        revokeAllUserAccess.execute(event.userId());
    }
}
