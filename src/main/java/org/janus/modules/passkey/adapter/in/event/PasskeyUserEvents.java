package org.janus.modules.passkey.adapter.in.event;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;
import lombok.RequiredArgsConstructor;
import org.janus.modules.identity.domain.event.AccountClaimed;
import org.janus.modules.identity.domain.event.UserDeleted;
import org.janus.modules.passkey.port.in.passkey.IManagePasskeysUseCase;

/**
 * What the module does when something happens to a user. It runs in the transaction of who caused it.
 */
@ApplicationScoped
@RequiredArgsConstructor
public class PasskeyUserEvents {

    private final IManagePasskeysUseCase passkeys;

    void forget(@Observes UserDeleted event) {
        passkeys.removeAll(event.userId());
    }

    void forget(@Observes AccountClaimed event) {
        passkeys.removeAll(event.userId());
    }
}
