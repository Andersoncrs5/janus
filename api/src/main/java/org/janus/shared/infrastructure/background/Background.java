package org.janus.shared.infrastructure.background;

import io.opentelemetry.context.Scope;
import io.quarkus.runtime.ShutdownEvent;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;
import lombok.extern.slf4j.Slf4j;
import org.janus.shared.infrastructure.observability.RequestTrace;

import java.time.Duration;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/**
 * Runs what somebody asked for, but does not wait for. The work goes on in the trace of who asked. Everything else of a
 * request is not there, because the request may be over by then.
 */
@Slf4j
@ApplicationScoped
public class Background {

    private static final Duration LAST_CHANCE = Duration.ofSeconds(5);

    /**
     * Not the executor of Quarkus, which shares the context of the request with the work and clears it in the middle.
     */
    private final ExecutorService executor =
            Executors.newThreadPerTaskExecutor(Thread.ofVirtual().name("background-", 0).factory());

    /**
     * Nobody is there to hear about a failure, so it only goes to the log.
     */
    public void run(Runnable work) {
        String trace = RequestTrace.current();
        executor.execute(() -> {
            try (Scope _ = RequestTrace.resume(trace)) {
                work.run();
            } catch (RuntimeException problem) {
                log.error("Something that runs in the background failed", problem);
            }
        });
    }

    /**
     * Lets the work that is almost done come to its end.
     */
    void stop(@Observes ShutdownEvent event) throws InterruptedException {
        executor.shutdown();
        if (!executor.awaitTermination(LAST_CHANCE.toMillis(), TimeUnit.MILLISECONDS)) {
            log.warn("The application stops in the middle of something that runs in the background");
        }
    }
}
