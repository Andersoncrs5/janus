package org.janus.shared.infrastructure.web;

import org.janus.shared.domain.client.Provenance;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import static org.assertj.core.api.Assertions.assertThat;

@QuarkusTest
@DisplayName("CurrentProvenance")
class CurrentProvenanceTest {

    @Inject
    CurrentProvenance currentProvenance;

    @Test
    @DisplayName("knows nobody outside of a request, as in a job")
    void job() {
        assertThat(currentProvenance.get()).isEqualTo(new Provenance(null, null, null));
    }

    @Test
    @DisplayName("knows nobody in a thread that no request started")
    void otherThread() throws Exception {
        try (ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor()) {
            assertThat(executor.submit(() -> currentProvenance.get()).get()).isEqualTo(new Provenance(null, null, null));
        }
    }
}
