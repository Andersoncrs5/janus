package org.janus.modules.audit.application.service.record;

import jakarta.annotation.Nullable;
import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.audit.domain.record.AuditFilter;
import org.janus.modules.audit.domain.record.AuditRecord;
import org.janus.modules.audit.port.in.record.IFindAuditRecordsUseCase;
import org.janus.modules.audit.port.out.AuditLogRepository;
import org.janus.shared.domain.page.Slice;

@ApplicationScoped
@RequiredArgsConstructor
public class FindAuditRecordsUseCase implements IFindAuditRecordsUseCase {

    private final AuditLogRepository repository;

    @Override
    public Slice<AuditRecord> execute(AuditFilter filter, @Nullable Long before, int size) {
        return Slice.of(repository.find(filter, before, size + 1), size, AuditRecord::id);
    }
}
