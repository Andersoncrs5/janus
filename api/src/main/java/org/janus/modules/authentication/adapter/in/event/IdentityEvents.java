package org.janus.modules.authentication.adapter.in.event;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;
import lombok.RequiredArgsConstructor;
import org.janus.modules.authentication.port.in.session.IManageSessionsUseCase;
import org.janus.modules.device.domain.event.DeviceForgotten;
import org.janus.modules.device.domain.event.DeviceRevoked;
import org.janus.modules.identity.domain.event.AccountClaimed;
import org.janus.modules.identity.domain.event.PasswordChanged;
import org.janus.modules.identity.domain.event.UserDeactivated;
import org.janus.modules.identity.domain.event.UserDeleted;

/**
 * What the module does when something happens to a user or to a device. It runs in the transaction of who caused it.
 */
@ApplicationScoped
@RequiredArgsConstructor
public class IdentityEvents {

    private final IManageSessionsUseCase sessions;

    void endSessions(@Observes UserDeactivated event) {
        sessions.endAll(event.userId());
    }

    void endSessions(@Observes UserDeleted event) {
        sessions.endAll(event.userId());
    }

    void endSessions(@Observes PasswordChanged event) {
        sessions.endAll(event.userId());
    }

    void endSessions(@Observes AccountClaimed event) {
        sessions.endAll(event.userId());
    }

    void endSessions(@Observes DeviceRevoked event) {
        sessions.endOnDevice(event.userId(), event.deviceId());
    }

    void endSessions(@Observes DeviceForgotten event) {
        sessions.endOnDevice(event.userId(), event.deviceId());
    }
}
