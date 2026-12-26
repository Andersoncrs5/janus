package org.janus.modules.reliability.port.in.outbox;

import org.janus.shared.domain.result.Result;

import java.util.Map;

public interface ISendSnapshotUseCase {

    /**
     * Tells other systems how everything is now, for the ones that did not hear the events from the start.
     *
     * @return how many records of each kind they hear about
     */
    Result<Map<String, Long>> execute();
}
