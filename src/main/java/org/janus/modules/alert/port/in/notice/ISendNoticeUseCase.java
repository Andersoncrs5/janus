package org.janus.modules.alert.port.in.notice;

import org.janus.modules.alert.domain.notice.SecurityNotice;

import java.util.UUID;

public interface ISendNoticeUseCase {

    /**
     * Tells the user that something happened to the account just now.
     */
    void execute(UUID userId, SecurityNotice notice);
}
