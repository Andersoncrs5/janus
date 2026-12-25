package org.janus.shared.infrastructure.background;

import io.opentelemetry.api.trace.Span;
import io.opentelemetry.api.trace.SpanContext;
import io.opentelemetry.api.trace.TraceFlags;
import io.opentelemetry.api.trace.TraceState;
import io.opentelemetry.context.Scope;
import io.quarkus.runtime.ShutdownEvent;
import org.janus.shared.infrastructure.observability.RequestTrace;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.locks.LockSupport;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

@Tag("unit")
@DisplayName("Background")
class BackgroundTest {

    private final Background background = new Background();

    @AfterEach
    void stop() throws InterruptedException {
        background.stop(new ShutdownEvent());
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

    @Test
    @DisplayName("goes on in the trace of who asked")
    void trace() {
        SpanContext request = SpanContext.create("0af7651916cd43dd8448eb211c80319c", "b7ad6b7169203331",
                TraceFlags.getSampled(), TraceState.getDefault());
        CompletableFuture<String> trace = new CompletableFuture<>();
        CompletableFuture<Boolean> noTrace = new CompletableFuture<>();

        try (Scope _ = Span.wrap(request).makeCurrent()) {
            background.run(() -> trace.complete(RequestTrace.current()));
        }
        background.run(() -> noTrace.complete(RequestTrace.current() == null));

        assertThat(trace).succeedsWithin(Duration.ofSeconds(5))
                .isEqualTo("00-0af7651916cd43dd8448eb211c80319c-b7ad6b7169203331-01");
        assertThat(noTrace).succeedsWithin(Duration.ofSeconds(5)).isEqualTo(true);
    }

    @Test
    @DisplayName("lets the work come to its end when the application stops")
    void stops() throws InterruptedException {
        AtomicBoolean isDone = new AtomicBoolean();
        background.run(() -> {
            LockSupport.parkNanos(Duration.ofMillis(200).toNanos());
            isDone.set(true);
        });

        background.stop(new ShutdownEvent());

        assertThat(isDone).isTrue();
    }
}
