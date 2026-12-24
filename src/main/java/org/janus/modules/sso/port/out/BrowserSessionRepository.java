package org.janus.modules.sso.port.out;

import org.janus.modules.sso.domain.session.BrowserSession;

import java.time.OffsetDateTime;
import java.util.Optional;

/**
 * Which session each browser goes on with.
 */
public interface BrowserSessionRepository {

    void insert(String tokenHash, BrowserSession session);

    Optional<BrowserSession> find(String tokenHash);

    void use(String tokenHash, OffsetDateTime now);

    /**
     * @return what was there
     */
    Optional<BrowserSession> delete(String tokenHash);
}
