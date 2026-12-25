package org.janus.modules.activity.port.in.request;

import jakarta.annotation.Nullable;
import org.janus.modules.activity.domain.request.RequestRecord;
import org.janus.modules.activity.domain.request.RequestRecordFilter;
import org.janus.shared.domain.page.Slice;

public interface IFindRequestsUseCase {

    /**
     * The newest first.
     */
    Slice<RequestRecord> execute(RequestRecordFilter filter, @Nullable Long before, int size);
}
