package org.janus.modules.audit.adapter.in.schedule;

import org.janus.modules.audit.port.in.chain.IChainAuditRecordsUseCase;
import org.janus.support.TestClock;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Duration;

import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("Jobs of the audit log")
class AuditJobsTest {

    @Mock
    IChainAuditRecordsUseCase chainRecords;

    @Spy
    TestClock clock = new TestClock();

    @InjectMocks
    AuditJobs jobs;

    @Test
    @DisplayName("go on until every record has its place")
    void untilNothingWaits() {
        when(chainRecords.execute()).thenReturn(true, true, false);

        jobs.chain();

        verify(chainRecords, times(3)).execute();
    }

    @Test
    @DisplayName("complain once a minute, and not every second, when the chain cannot go on")
    void broken() {
        when(chainRecords.execute()).thenThrow(new IllegalStateException("The end of the audit log was changed"));

        jobs.chain();
        clock.advance(Duration.ofSeconds(59));
        jobs.chain();
        verify(chainRecords, times(1)).execute();

        clock.advance(Duration.ofSeconds(1));
        jobs.chain();
        verify(chainRecords, times(2)).execute();
    }
}
