package org.janus.modules.identity.adapter.in.schedule;

import org.janus.modules.identity.port.in.personal.IEraseDeletedUsersUseCase;
import org.janus.shared.domain.job.JobReport;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("EraseDeletedUsersJob")
class EraseDeletedUsersJobTest {

    private static final UUID ANA = UUID.randomUUID();
    private static final UUID BOB = UUID.randomUUID();
    private static final UUID EVA = UUID.randomUUID();

    @Mock
    IEraseDeletedUsersUseCase eraseUsers;

    @InjectMocks
    EraseDeletedUsersJob job;

    @Test
    @DisplayName("forgets the users a few at a time, until there are no more")
    void all() {
        when(eraseUsers.find()).thenReturn(List.of(ANA, BOB), List.of(EVA), List.of());

        assertThat(job.run()).isEqualTo(JobReport.done("3 users forgotten"));

        verify(eraseUsers).erase(ANA);
        verify(eraseUsers).erase(BOB);
        verify(eraseUsers).erase(EVA);
    }

    @Test
    @DisplayName("goes on with the others when one fails, tries it once only, and says so")
    void oneFails() {
        when(eraseUsers.find()).thenReturn(List.of(ANA, BOB), List.of(ANA, EVA), List.of(ANA));
        doThrow(new IllegalStateException("the database is out")).when(eraseUsers).erase(ANA);

        assertThat(job.run()).isEqualTo(JobReport.failed("2 users forgotten, but not 1 others"));

        verify(eraseUsers, times(1)).erase(ANA);
        verify(eraseUsers).erase(EVA);
    }

    @Test
    @DisplayName("has nothing to do on most days")
    void nobody() {
        when(eraseUsers.find()).thenReturn(List.of());

        assertThat(job.run()).isEqualTo(JobReport.done("0 users forgotten"));

        verify(eraseUsers, never()).erase(any());
    }
}
