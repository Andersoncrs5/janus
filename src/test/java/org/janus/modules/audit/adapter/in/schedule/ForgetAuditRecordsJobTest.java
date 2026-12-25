package org.janus.modules.audit.adapter.in.schedule;

import org.janus.modules.audit.port.in.chain.IForgetAuditRecordsUseCase;
import org.janus.shared.domain.job.JobReport;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("ForgetAuditRecordsJob")
class ForgetAuditRecordsJobTest {

    @Mock
    IForgetAuditRecordsUseCase forgetRecords;

    @InjectMocks
    ForgetAuditRecordsJob job;

    @Test
    @DisplayName("goes on until no record is too old")
    void untilNothingIsOld() {
        when(forgetRecords.execute()).thenReturn(1_000, 12, 0);

        assertThat(job.run()).isEqualTo(JobReport.done("1012 old records deleted"));

        verify(forgetRecords, times(3)).execute();
    }
}
