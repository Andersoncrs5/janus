package org.janus.modules.alert.port.in.notice;

import org.janus.modules.authentication.domain.event.UnusualLogin;

public interface ITellOfUnusualLoginUseCase {

    /**
     * Asks the user whether it was them.
     */
    void execute(UnusualLogin login);
}
