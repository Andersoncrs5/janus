package org.janus.shared.domain.retry;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.Duration;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

@Tag("unit")
@DisplayName("DoublingDelay")
class DoublingDelayTest {

    private static final DoublingDelay DELAY = new DoublingDelay(Duration.ofSeconds(30), Duration.ofHours(1));

    @ParameterizedTest(name = "after attempt {0} waits {1}")
    @CsvSource({"1, PT30S", "2, PT1M", "3, PT2M", "7, PT32M", "8, PT1H", "30, PT1H", "2147483647, PT1H"})
    @DisplayName("waits twice as long after each attempt, until it is long enough")
    void waits(int attempts, Duration wait) {
        assertThat(DELAY.after(attempts)).isEqualTo(wait);
    }

    @Test
    @DisplayName("waits up to a fifth longer to spread what failed together, so that it does not come back together")
    void spreads() {
        Set<Duration> waits = Stream.generate(() -> DELAY.spreadAfter(2)).limit(100).collect(Collectors.toSet());

        assertThat(waits).hasSizeGreaterThan(50)
                .allSatisfy(wait -> assertThat(wait).isBetween(Duration.ofSeconds(60), Duration.ofSeconds(72)));
    }
}
