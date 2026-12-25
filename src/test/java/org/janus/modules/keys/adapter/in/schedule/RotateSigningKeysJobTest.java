package org.janus.modules.keys.adapter.in.schedule;

import org.janus.modules.keys.port.in.key.IManageSigningKeysUseCase;
import org.janus.shared.domain.job.JobReport;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("RotateSigningKeysJob")
class RotateSigningKeysJobTest {

    @Mock
    IManageSigningKeysUseCase manageKeys;

    @InjectMocks
    RotateSigningKeysJob job;

    @ParameterizedTest
    @CsvSource({"true, A new key signs the tokens", "false, The current key goes on"})
    @DisplayName("says whether there is a new key")
    void rotates(boolean isNew, String report) {
        when(manageKeys.rotateWhenDue()).thenReturn(isNew);

        assertThat(job.run()).isEqualTo(JobReport.done(report));
    }
}
