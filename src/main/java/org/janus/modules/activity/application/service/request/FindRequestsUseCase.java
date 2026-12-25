package org.janus.modules.activity.application.service.request;

import jakarta.annotation.Nullable;
import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.activity.domain.request.RequestRecord;
import org.janus.modules.activity.domain.request.RequestRecordFilter;
import org.janus.modules.activity.port.in.request.IFindRequestsUseCase;
import org.janus.modules.activity.port.out.RequestLogRepository;
import org.janus.shared.domain.page.Slice;

@ApplicationScoped
@RequiredArgsConstructor
public class FindRequestsUseCase implements IFindRequestsUseCase {

    private final RequestLogRepository repository;

    @Override
    public Slice<RequestRecord> execute(RequestRecordFilter filter, @Nullable Long before, int size) {
        return Slice.of(repository.find(filter, before, size + 1), size, RequestRecord::id);
    }
}
