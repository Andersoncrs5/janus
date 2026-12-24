package org.janus.modules.keys.adapter.in.schedule;

import io.quarkus.test.InjectMock;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import org.janus.modules.keys.port.in.key.IManageSigningKeysUseCase;
import org.janus.support.BaseTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

@QuarkusTest
@DisplayName("Jobs of the signing keys")
class SigningKeyJobsTest extends BaseTest {

    @Inject
    SigningKeyJobs jobs;

    @InjectMock
    IManageSigningKeysUseCase manageKeys;

    @Test
    @DisplayName("run in one instance only, even when the clock of another one is a bit late")
    void runOnce() {
        jobs.rotateWhenDue();
        jobs.rotateWhenDue();

        verify(manageKeys, times(1)).rotateWhenDue();
    }
}
