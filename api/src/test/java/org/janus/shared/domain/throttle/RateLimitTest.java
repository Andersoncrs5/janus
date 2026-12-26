package org.janus.shared.domain.throttle;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.OffsetDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.janus.shared.domain.throttle.ThrottleState.NOT_BLOCKED;

@Tag("unit")
@DisplayName("RateLimit")
class RateLimitTest {

    private static final OffsetDateTime NOW = OffsetDateTime.parse("2030-01-01T00:00:00Z");
    private static final OffsetDateTime END = NOW.plusMinutes(10);

    private final RateLimit policy = new RateLimit(3, Duration.ofMinutes(15));

    @Test
    @DisplayName("opens a window with the first attempt")
    void firstAttempt() {
        assertThat(policy.next(new ThrottleState(0, NOW, NOW), NOW))
                .isEqualTo(new ThrottleState(1, NOT_BLOCKED, NOW.plusMinutes(15)));
    }

    @Test
    @DisplayName("counts the attempts of the window, whose last one blocks the next until it ends")
    void limit() {
        assertThat(policy.next(new ThrottleState(1, NOW, END), NOW)).isEqualTo(new ThrottleState(2, NOT_BLOCKED, END));
        assertThat(policy.next(new ThrottleState(2, NOW, END), NOW)).isEqualTo(new ThrottleState(3, END, END));
    }

    @Test
    @DisplayName("opens another window when the last one ended")
    void nextWindow() {
        assertThat(policy.next(new ThrottleState(3, NOW, NOW), NOW))
                .isEqualTo(new ThrottleState(1, NOT_BLOCKED, NOW.plusMinutes(15)));
    }
}
