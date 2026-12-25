package org.janus.modules.activity.port.in.request;

import org.janus.modules.activity.domain.request.RequestRecord;

public interface IRecordRequestUseCase {

    /**
     * Never waits, because the server has other requests to answer. The request is in the database a moment later.
     */
    void execute(RequestRecord request);
}
