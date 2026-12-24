package org.janus.modules.alert.port.in.notice;

import org.janus.modules.apikey.domain.event.ApiKeyExpiring;

public interface IRemindOfExpiringKeyUseCase {

    /**
     * Tells the owner while there is time to put another key in the place of this one.
     */
    void execute(ApiKeyExpiring key);
}
