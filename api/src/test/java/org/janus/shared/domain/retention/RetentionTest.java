package org.janus.shared.domain.retention;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.OffsetDateTime;

import static org.assertj.core.api.Assertions.assertThat;

@Tag("unit")
@DisplayName("Retention")
class RetentionTest {

    private static final OffsetDateTime NOW = OffsetDateTime.parse("2026-07-01T10:00:00Z");

    @Test
    @DisplayName("gives up what is older than it keeps")
    void forgets() {
        assertThat(new Retention(true, Duration.ofDays(30)).limit(NOW)).contains(NOW.minusDays(30));
        assertThat(Retention.of(Duration.ZERO).limit(NOW)).contains(NOW);
    }

    @Test
    @DisplayName("gives up nothing when all of it stays")
    void keeps() {
        assertThat(new Retention(false, Duration.ofDays(30)).limit(NOW)).isEmpty();
    }
}
