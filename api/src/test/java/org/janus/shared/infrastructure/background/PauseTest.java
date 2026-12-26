package org.janus.shared.infrastructure.background;

import io.quarkus.runtime.ShutdownEvent;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import java.time.Duration;
import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;

@Tag("unit")
@DisplayName("Pause")
@Timeout(10)
class PauseTest {

    private final Pause pause = new Pause();

    @Test
    @DisplayName("lasts as long as it should")
    void lasts() {
        long start = System.nanoTime();

        assertThat(pause.passes(Duration.ofMillis(50))).isTrue();

        assertThat(Duration.ofNanos(System.nanoTime() - start)).isGreaterThanOrEqualTo(Duration.ofMillis(50));
        assertThat(pause.isStopping()).isFalse();
    }

    @Test
    @DisplayName("ends at once when the application stops, so that nothing holds it")
    void stops() {
        CompletableFuture<Boolean> waiting = CompletableFuture.supplyAsync(() -> pause.passes(Duration.ofHours(1)));

        pause.stop(new ShutdownEvent());

        assertThat(waiting.join()).isFalse();
        assertThat(pause.isStopping()).isTrue();
        assertThatIllegalStateException().isThrownBy(() -> pause.last(Duration.ofHours(1)))
                .withMessage("The application stops");
    }

    @Test
    @DisplayName("ends when somebody interrupts the thread, which stays interrupted")
    void interrupted() {
        Thread.currentThread().interrupt();

        assertThat(pause.passes(Duration.ofHours(1))).isFalse();
        assertThat(Thread.interrupted()).isTrue();
    }
}
