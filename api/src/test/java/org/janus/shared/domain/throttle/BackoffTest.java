package org.janus.shared.domain.throttle;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.Duration;
import java.time.OffsetDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.janus.shared.domain.throttle.ThrottleState.NOT_BLOCKED;

@Tag("unit")
@DisplayName("Backoff")
class BackoffTest {

    private static final OffsetDateTime NOW = OffsetDateTime.parse("2030-01-01T00:00:00Z");

    private final Backoff policy =
            new Backoff(3, Duration.ofSeconds(30), Duration.ofMinutes(15), Duration.ofDays(1));

    private ThrottleState after(int attempts) {
        return policy.next(new ThrottleState(attempts - 1, NOW, NOW.plusHours(1)), NOW);
    }

    @ParameterizedTest
    @CsvSource({
            "3, PT30S",
            "4, PT1M",
            "5, PT2M",
            "7, PT8M",
            "8, PT15M",
            "1000, PT15M",
            "2147483647, PT15M",
    })
    @DisplayName("makes each attempt after the free ones wait twice as long, up to a maximum")
    void delays(int attempts, Duration delay) {
        assertThat(after(attempts))
                .returns(attempts, ThrottleState::attempts)
                .returns(NOW.plus(delay), ThrottleState::blockedUntil)
                .returns(NOW.plusDays(1), ThrottleState::forgetAt);
    }

    @ParameterizedTest
    @ValueSource(ints = {1, 2})
    @DisplayName("lets nobody wait after the free ones")
    void freeAttempts(int attempts) {
        assertThat(after(attempts)).isEqualTo(new ThrottleState(attempts, NOT_BLOCKED, NOW.plusDays(1)));
    }

    @Test
    @DisplayName("starts again when nobody tried for long")
    void forgets() {
        assertThat(policy.next(new ThrottleState(9, NOW.minusHours(23), NOW), NOW))
                .isEqualTo(new ThrottleState(1, NOT_BLOCKED, NOW.plusDays(1)));
    }
}
