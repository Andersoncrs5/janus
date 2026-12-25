package org.janus.shared.infrastructure.web;

import io.quarkus.test.junit.QuarkusTest;
import jakarta.enterprise.context.control.ActivateRequestContext;
import jakarta.inject.Inject;
import org.janus.shared.domain.client.Provenance;
import org.janus.shared.domain.security.Caller;
import org.janus.shared.infrastructure.security.access.RequestCaller;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import static org.assertj.core.api.Assertions.assertThat;

@QuarkusTest
@Tag("integration")
@DisplayName("CurrentProvenance")
class CurrentProvenanceTest {

    @Inject
    CurrentProvenance currentProvenance;

    @Inject
    RequestCaller requestCaller;

    @Test
    @DisplayName("knows nobody outside of a request, as in a job")
    void job() {
        assertThat(currentProvenance.get()).isEqualTo(new Provenance(null, null, null));
    }

    @Test
    @ActivateRequestContext
    @DisplayName("knows who is behind something that did not come through HTTP")
    void command() {
        Caller shop = Caller.builder().type(Caller.Type.APPLICATION).applicationId(UUID.randomUUID()).build();
        requestCaller.setCaller(shop);

        assertThat(currentProvenance.get()).isEqualTo(new Provenance(shop, null, null));
    }

    @Test
    @DisplayName("knows nobody in a thread that no request started")
    void otherThread() throws Exception {
        try (ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor()) {
            assertThat(executor.submit(() -> currentProvenance.get()).get())
                    .isEqualTo(new Provenance(null, null, null));
        }
    }
}
