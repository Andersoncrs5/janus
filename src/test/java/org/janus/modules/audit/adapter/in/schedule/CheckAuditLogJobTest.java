package org.janus.modules.audit.adapter.in.schedule;

import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.janus.modules.audit.domain.chain.ChainPlace;
import org.janus.modules.audit.domain.chain.IntegrityProblem;
import org.janus.modules.audit.domain.chain.IntegrityReport;
import org.janus.modules.audit.port.in.chain.ICheckAuditLogUseCase;
import org.janus.shared.domain.job.JobReport;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("CheckAuditLogJob")
class CheckAuditLogJobTest {

    @Mock
    ICheckAuditLogUseCase checkLog;

    @Spy
    MeterRegistry meters = new SimpleMeterRegistry();

    @InjectMocks
    CheckAuditLogJob job;

    static Stream<Arguments> reports() {
        ChainPlace last = new ChainPlace(42, "the-hash");
        return Stream.of(
                argumentSet("where the log ends, which is a proof when somebody cuts it later",
                        new IntegrityReport(40, 0, last, List.of()),
                        JobReport.done("The audit log is intact: "
                                + "it has 40 records, and the hash of the last one, 42, is the-hash"),
                        0),
                argumentSet("that somebody changed the log",
                        new IntegrityReport(40, 0, last,
                                List.of(new IntegrityProblem(IntegrityProblem.Kind.MISSING, 7, 9))),
                        JobReport.needsSomebody("Somebody changed the audit log: [MISSING 7 to 9]"),
                        1));
    }

    @ParameterizedTest
    @MethodSource("reports")
    @DisplayName("tells")
    void check(IntegrityReport integrity, JobReport report, int problems) {
        when(checkLog.execute()).thenReturn(integrity);

        assertThat(job.run()).isEqualTo(report);

        assertThat(meters.get("janus.audit.problems").gauge().value()).isEqualTo(problems);
    }
}
