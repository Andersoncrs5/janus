package org.janus.modules.alert.port.in.notice;

import org.janus.modules.authentication.domain.event.UserImpersonated;

public interface ITellOfImpersonationUseCase {

    /**
     * Tells the user that an operator is in their account, and why. It does not say who the operator is.
     */
    void execute(UserImpersonated impersonation);
}
