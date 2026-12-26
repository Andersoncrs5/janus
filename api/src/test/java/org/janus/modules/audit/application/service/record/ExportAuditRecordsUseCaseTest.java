package org.janus.modules.audit.application.service.record;

import jakarta.enterprise.event.Event;
import org.janus.modules.audit.AuditSamples;
import org.janus.modules.audit.domain.chain.ChainedRecord;
import org.janus.modules.audit.domain.event.AuditLogExported;
import org.janus.modules.audit.domain.record.AuditFilter;
import org.janus.modules.audit.port.out.AuditLogRepository;
import org.janus.shared.domain.event.DomainEvent;
import org.janus.shared.domain.security.Caller;
import org.janus.support.TestClock;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Collections;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("ExportAuditRecordsUseCase")
class ExportAuditRecordsUseCaseTest {

    private static final int BATCH = 1_000;
    private static final Caller OPERATOR = Caller.builder().userId(UUID.randomUUID()).build();
    private static final AuditFilter FILTER = AuditFilter.builder().event("door.opened").build();

    @Mock
    AuditLogRepository repository;

    @Mock
    Event<DomainEvent> events;

    @Spy
    TestClock clock = new TestClock();

    @InjectMocks
    ExportAuditRecordsUseCase useCase;

    private AuditFilter untilNow;

    @BeforeEach
    void setUp() {
        untilNow = AuditFilter.builder().event("door.opened").to(clock.now()).build();
    }

    @Test
    @DisplayName("gives all the records, reading some at a time, after telling who takes them away")
    void exports() {
        List<ChainedRecord> chain = AuditSamples.chain(Collections.nCopies(BATCH + 2, "a").toArray(String[]::new));
        when(repository.findInOrder(untilNow, 0, BATCH)).thenReturn(chain.subList(0, BATCH));
        when(repository.findInOrder(untilNow, BATCH, BATCH)).thenReturn(chain.subList(BATCH, BATCH + 2));

        List<ChainedRecord> exported = useCase.execute(FILTER, OPERATOR).toList();

        assertThat(exported).isEqualTo(chain);
        InOrder order = inOrder(events, repository);
        order.verify(events).fire(new AuditLogExported(OPERATOR.id()));
        order.verify(repository).findInOrder(untilNow, 0, BATCH);
        order.verify(repository).findInOrder(untilNow, BATCH, BATCH);
        order.verifyNoMoreInteractions();
    }

    @Test
    @DisplayName("does not go beyond the date that somebody asks for")
    void until() {
        AuditFilter filter = AuditFilter.builder().to(clock.now().minusDays(1)).build();
        when(repository.findInOrder(filter, 0, BATCH)).thenReturn(List.of());

        assertThat(useCase.execute(filter, OPERATOR)).isEmpty();
    }
}
