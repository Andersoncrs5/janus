package org.janus.modules.reliability.domain.outbox;

import java.util.Set;

/**
 * What came out of publishing some of the events that wait.
 *
 * @param more        whether others may still be waiting
 * @param stuckTopics the ones that did not take an event, which has to go again later, before the ones after it
 */
public record Published(boolean more, Set<String> stuckTopics) {

    public static final Published NOTHING = new Published(false, Set.of());
}
