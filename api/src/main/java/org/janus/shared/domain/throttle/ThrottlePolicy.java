package org.janus.shared.domain.throttle;

import java.time.OffsetDateTime;

/**
 * How long to wait after how many attempts.
 */
public interface ThrottlePolicy {

    /**
     * @return the state after one more attempt
     */
    ThrottleState next(ThrottleState state, OffsetDateTime now);
}
