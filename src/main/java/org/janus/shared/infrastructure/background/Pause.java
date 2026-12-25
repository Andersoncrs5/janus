package org.janus.shared.infrastructure.background;

import jakarta.enterprise.context.ApplicationScoped;

import java.time.Duration;

/**
 * Waits. Tests do not.
 */
@ApplicationScoped
public class Pause {

    /**
     * @throws IllegalStateException when the application stops meanwhile
     */
    public void last(Duration duration) {
        try {
            Thread.sleep(duration);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("The application stops", e);
        }
    }
}
