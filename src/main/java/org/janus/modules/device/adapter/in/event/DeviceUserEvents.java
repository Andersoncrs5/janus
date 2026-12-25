package org.janus.modules.device.adapter.in.event;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;
import lombok.RequiredArgsConstructor;
import org.janus.modules.device.port.in.IManageDevicesUseCase;
import org.janus.modules.device.port.in.ITrustDeviceUseCase;
import org.janus.modules.identity.domain.event.AccountClaimed;
import org.janus.modules.identity.domain.event.PasswordChanged;
import org.janus.modules.identity.domain.event.UserDeactivated;
import org.janus.modules.identity.domain.event.UserDeleted;
import org.janus.modules.mfa.domain.event.SecondFactorEnabled;

/**
 * What the module does when something happens to a user. It runs in the transaction of who caused it.
 */
@ApplicationScoped
@RequiredArgsConstructor
public class DeviceUserEvents {

    private final IManageDevicesUseCase devices;
    private final ITrustDeviceUseCase trust;

    void forget(@Observes UserDeleted event) {
        devices.forgetAll(event.userId());
    }

    /**
     * Whoever had the account before must not get in with a device that they trusted.
     */
    void forget(@Observes AccountClaimed event) {
        devices.forgetAll(event.userId());
    }

    /**
     * It changes when somebody else may know it, and that person may have trusted a device too.
     */
    void distrust(@Observes PasswordChanged event) {
        trust.endAll(event.userId());
    }

    /**
     * Nobody had to show it when they trusted the devices.
     */
    void distrust(@Observes SecondFactorEnabled event) {
        trust.endAll(event.userId());
    }

    void distrust(@Observes UserDeactivated event) {
        trust.endAll(event.userId());
    }
}
