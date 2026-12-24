package org.janus.modules.audit.application.service.record;

import jakarta.annotation.Nullable;
import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.audit.domain.record.AuditFilter;
import org.janus.modules.audit.domain.record.AuditPage;
import org.janus.modules.audit.domain.record.AuditRecord;
import org.janus.modules.audit.port.in.record.IFindAuditRecordsUseCase;
import org.janus.modules.audit.port.out.AuditLogRepository;

import java.util.List;

@ApplicationScoped
@RequiredArgsConstructor
public class FindAuditRecordsUseCase implements IFindAuditRecordsUseCase {

    private final AuditLogRepository repository;

    @Override
    public AuditPage execute(AuditFilter filter, @Nullable Long before, int size) {
        List<AuditRecord> found = repository.find(filter, before, size + 1);
        if (found.size() <= size) {
            return new AuditPage(found, null);
        }
        List<AuditRecord> page = found.subList(0, size);
        return new AuditPage(page, page.getLast().id());
    }
}
