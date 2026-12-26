package org.janus.modules.social.port.out;

import org.janus.modules.social.domain.visit.SocialVisit;

import java.time.OffsetDateTime;
import java.util.Optional;

public interface SocialVisitRepository {

    void insert(String stateHash, SocialVisit visit, OffsetDateTime expiresAt);

    /**
     * @return the visit, once, unless it took too long
     */
    Optional<SocialVisit> take(String stateHash, OffsetDateTime now);
}
