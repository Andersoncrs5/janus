package org.janus.modules.audit.adapter.in.schedule;

import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.janus.modules.audit.domain.chain.ChainPlace;
import org.janus.modules.audit.domain.chain.IntegrityProblem;
import org.janus.modules.audit.domain.chain.IntegrityReport;
import org.janus.modules.audit.port.in.chain.IChainAuditRecordsUseCase;
import org.janus.modules.audit.port.in.chain.ICheckAuditLogUseCase;
import org.janus.modules.audit.port.in.chain.IForgetAuditRecordsUseCase;
import org.janus.support.CapturedLog;
import org.janus.support.TestClock;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Duration;
import java.util.List;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("Jobs of the audit log")
class AuditJobsTest {

    @Mock
    IChainAuditRecordsUseCase chainRecords;

    @Mock
    ICheckAuditLogUseCase checkLog;

    @Mock
    IForgetAuditRecordsUseCase forgetRecords;

    @Spy
    TestClock clock = new TestClock();

    @Spy
    MeterRegistry meters = new SimpleMeterRegistry();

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

    static Stream<Arguments> reports() {
        ChainPlace last = new ChainPlace(42, "the-hash");
        return Stream.of(
                argumentSet("where the log ends, which is a proof when somebody cuts it later",
                        new IntegrityReport(40, 0, last, List.of()),
                        "INFO The audit log is intact: it has 40 records, and the hash of the last one, 42, is the-hash",
                        0),
                argumentSet("that somebody changed the log",
                        new IntegrityReport(40, 0, last,
                                List.of(new IntegrityProblem(IntegrityProblem.Kind.MISSING, 7, 9))),
                        "ERROR Somebody changed the audit log: [MISSING 7 to 9]",
                        1));
    }

    @ParameterizedTest
    @MethodSource("reports")
    @DisplayName("tell in the log of the application, and in the metrics,")
    void check(IntegrityReport report, String line, int problems) {
        when(checkLog.execute()).thenReturn(report);

        try (CapturedLog log = new CapturedLog(AuditJobs.class)) {
            jobs.check();

            assertThat(log.lines()).containsExactly(line);
        }
        assertThat(meters.get("janus.audit.problems").gauge().value()).isEqualTo(problems);
    }

    @Test
    @DisplayName("go on until no record is too old")
    void untilNothingIsOld() {
        when(forgetRecords.execute()).thenReturn(true, false);

        jobs.forget();

        verify(forgetRecords, times(2)).execute();
    }
}
