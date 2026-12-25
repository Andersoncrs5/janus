package org.janus.modules.oauth.adapter.in.schedule;

import org.janus.modules.oauth.port.in.logout.ISendLogoutNoticesUseCase;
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
@DisplayName("LogoutJobs")
class LogoutJobsTest {

    @Mock
    ISendLogoutNoticesUseCase sendNotices;

    @InjectMocks
    LogoutJobs jobs;

    @Test
    @DisplayName("tells applications about the logouts that wait")
    void sends() {
        jobs.sendLogoutNotices();

        verify(sendNotices).execute();
    }
}
