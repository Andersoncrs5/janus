package org.janus.modules.oauth.port.out;

import org.janus.modules.oauth.domain.logout.LogoutNotice;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

public interface LogoutNoticeRepository {

    void insert(LogoutNotice notice);

    /**
     * Takes the notices that wait for longer. Nobody else gets them before the given time, so they come back only when
     * who took them is gone.
     */
    List<LogoutNotice> claim(OffsetDateTime now, OffsetDateTime claimedUntil, int limit);

    void postpone(UUID id, OffsetDateTime nextAttemptAt);

    void delete(UUID id);
}
