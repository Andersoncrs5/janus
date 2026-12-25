package org.janus.modules.activity.port.out;

import jakarta.annotation.Nullable;
import org.janus.modules.activity.domain.request.RequestRecord;
import org.janus.modules.activity.domain.request.RequestRecordFilter;

import java.util.List;

public interface RequestLogRepository {

    void insertAll(List<RequestRecord> requests);

    /**
     * @param before the id of the last one that somebody has already seen, {@code null} to start with the newest one
     */
    List<RequestRecord> find(RequestRecordFilter filter, @Nullable Long before, int limit);
}
