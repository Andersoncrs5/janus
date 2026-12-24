package org.janus.modules.audit.application.service.record;

import org.janus.modules.audit.domain.record.AuditFilter;
import org.janus.modules.audit.domain.record.AuditPage;
import org.janus.modules.audit.domain.record.AuditRecord;
import org.janus.modules.audit.port.out.AuditLogRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("FindAuditRecordsUseCase")
class FindAuditRecordsUseCaseTest {

    private static final AuditFilter FILTER = AuditFilter.builder().event("door.opened").build();

    @Mock
    AuditLogRepository repository;

    @InjectMocks
    FindAuditRecordsUseCase useCase;

    private static AuditRecord record(long id) {
        return AuditRecord.builder().id(id).event("door.opened").build();
    }

    @Test
    @DisplayName("says where the next records start")
    void moreRecords() {
        when(repository.find(FILTER, 10L, 3)).thenReturn(List.of(record(9), record(8), record(6)));

        assertThat(useCase.execute(FILTER, 10L, 2))
                .returns(List.of(record(9), record(8)), AuditPage::records)
                .returns(8L, AuditPage::next);
    }

    @Test
    @DisplayName("says when there is nothing more")
    void lastRecords() {
        when(repository.find(FILTER, null, 3)).thenReturn(List.of(record(9), record(8)));

        assertThat(useCase.execute(FILTER, null, 2))
                .returns(List.of(record(9), record(8)), AuditPage::records)
                .returns(null, AuditPage::next);
    }
}
