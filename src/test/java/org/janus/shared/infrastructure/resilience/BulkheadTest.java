package org.janus.shared.infrastructure.resilience;

import org.janus.shared.domain.exception.UnavailableException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.awaitility.Awaitility.await;

@Tag("unit")
@DisplayName("Bulkhead")
class BulkheadTest {

    private final Bulkhead bulkhead = new Bulkhead(2, Duration.ofMillis(100));

    /**
     * Works until the test says so.
     */
    private Future<String> occupy(ExecutorService executor, CountDownLatch started, CountDownLatch end) {
        return executor.submit(() -> bulkhead.run(() -> {
            started.countDown();
            await(end);
            return "done";
        }));
    }

    private static void await(CountDownLatch latch) {
        try {
            assertThat(latch.await(5, TimeUnit.SECONDS)).isTrue();
        } catch (InterruptedException e) {
            throw new IllegalStateException(e);
        }
    }

    @Test
    @DisplayName("lets no more in than there are places, and tells the others to come back")
    void full() throws Exception {
        CountDownLatch started = new CountDownLatch(2);
        CountDownLatch end = new CountDownLatch(1);
        try (ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor()) {
            Future<String> first = occupy(executor, started, end);
            Future<String> second = occupy(executor, started, end);
            await(started);

            assertThatThrownBy(() -> bulkhead.run(() -> "too much"))
                    .isInstanceOf(UnavailableException.class)
                    .hasMessage("There is too much to do");

            end.countDown();
            assertThat(first.get()).isEqualTo("done");
            assertThat(second.get()).isEqualTo("done");
        }
        assertThat(bulkhead.run(() -> "there is a place again")).isEqualTo("there is a place again");
    }

    @Test
    @DisplayName("gives the place back when the work fails")
    void failure() {
        for (int i = 0; i < 5; i++) {
            assertThatIllegalStateException().isThrownBy(() -> bulkhead.run(() -> {
                throw new IllegalStateException("broken");
            })).withMessage("broken");
        }

        assertThat(bulkhead.run(() -> "fine")).isEqualTo("fine");
    }

    @Test
    @DisplayName("does not keep waiting when the application stops")
    void interrupted() {
        Thread.currentThread().interrupt();

        assertThatThrownBy(() -> bulkhead.run(() -> "never")).isInstanceOf(UnavailableException.class);

        assertThat(Thread.interrupted()).isTrue();
    }
}
