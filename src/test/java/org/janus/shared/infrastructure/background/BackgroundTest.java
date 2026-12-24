package org.janus.shared.infrastructure.background;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Background")
class BackgroundTest {

    private final ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();
    private final Background background = new Background(executor);

    @AfterEach
    void close() {
        executor.close();
    }

    @Test
    @DisplayName("does not make who asks wait")
    void doesNotWait() {
        CountDownLatch answered = new CountDownLatch(1);
        CompletableFuture<Boolean> done = new CompletableFuture<>();

        background.run(() -> done.complete(await(answered)));

        assertThat(done).isNotDone();
        answered.countDown();
        assertThat(done).succeedsWithin(Duration.ofSeconds(5)).isEqualTo(true);
    }

    private static boolean await(CountDownLatch latch) {
        try {
            return latch.await(5, TimeUnit.SECONDS);
        } catch (InterruptedException problem) {
            throw new IllegalStateException(problem);
        }
    }

    @Test
    @DisplayName("goes on with the others when something goes wrong with one")
    void failure() {
        CompletableFuture<String> done = new CompletableFuture<>();

        background.run(() -> {
            throw new IllegalStateException("broken");
        });
        background.run(() -> done.complete("done"));

        assertThat(done).succeedsWithin(Duration.ofSeconds(5)).isEqualTo("done");
    }
}
