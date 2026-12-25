package org.janus.modules.notification.adapter.in.schedule;

import org.janus.modules.notification.port.in.email.ISendEmailsUseCase;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("EmailJobs")
class EmailJobsTest {

    @Mock
    ISendEmailsUseCase sendEmails;

    @InjectMocks
    EmailJobs jobs;

    @Test
    @DisplayName("sends the e-mails that wait")
    void sends() {
        jobs.sendEmails();

        verify(sendEmails).execute();
    }
}
