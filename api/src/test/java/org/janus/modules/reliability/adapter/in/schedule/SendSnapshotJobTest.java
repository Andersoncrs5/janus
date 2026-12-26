package org.janus.modules.reliability.adapter.in.schedule;

import org.janus.modules.reliability.port.in.outbox.ISendSnapshotUseCase;
import org.janus.shared.domain.job.JobReport;
import org.janus.shared.domain.result.Result;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.LinkedHashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("SendSnapshotJob")
class SendSnapshotJobTest {

    @Mock
    ISendSnapshotUseCase sendSnapshot;

    @InjectMocks
    SendSnapshotJob job;

    @Test
    @DisplayName("says how much it told")
    void tells() {
        Map<String, Long> told = new LinkedHashMap<>();
        told.put("role", 3L);
        told.put("user", 1204L);
        when(sendSnapshot.execute()).thenReturn(Result.ok(told));

        assertThat(job.run()).isEqualTo(JobReport.done("Told how everything is: 3 of role, 1204 of user"));
    }

    @Test
    @DisplayName("fails when it cannot tell anybody")
    void fails() {
        when(sendSnapshot.execute()).thenReturn(Result.conflict("The events are off"));

        assertThat(job.run()).isEqualTo(JobReport.failed("The events are off"));
    }
}
