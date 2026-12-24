package org.janus.shared.infrastructure.background;

import io.quarkus.virtual.threads.VirtualThreads;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import lombok.extern.slf4j.Slf4j;

import java.util.concurrent.ExecutorService;

/**
 * Runs what somebody asked for, but does not wait for.
 */
@Slf4j
@ApplicationScoped
public class Background {

    private final ExecutorService executor;

    @Inject
    public Background(@VirtualThreads ExecutorService executor) {
        this.executor = executor;
    }

    /**
     * Nobody is there to hear about a failure, so it only goes to the log.
     */
    public void run(Runnable work) {
        executor.execute(() -> {
            try {
                work.run();
            } catch (RuntimeException problem) {
                log.error("Something that runs in the background failed", problem);
            }
        });
    }
}
