package org.janus.modules.job.domain;

import org.janus.modules.job.JobSamples;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;

import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;

@Tag("unit")
@DisplayName("JobState")
class JobStateTest {

    private static final OffsetDateTime NOW = OffsetDateTime.parse("2030-01-01T03:20:10Z");
    private static final JobState TOMORROW = JobSamples.state("clean", NOW.plusDays(1));
    private static final int RETRIES = 5;

    @ParameterizedTest(name = "after {0} failures: {1} to {2}")
    @CsvSource({"0, PT1M, PT1M12S", "1, PT2M, PT2M24S", "2, PT4M, PT4M48S", "4, PT16M, PT19M12S"})
    @DisplayName("runs again a bit later after it failed, and waits longer each time")
    void again(int failures, Duration shortest, Duration longest) {
        JobState failed = TOMORROW.toBuilder().failures(failures).build().afterFailure(NOW, RETRIES);

        assertThat(failed.failures()).isEqualTo(failures + 1);
        assertThat(failed.nextRunAt()).isBetween(NOW.plus(shortest), NOW.plus(longest));
        assertThat(failed.isRetry()).isTrue();
    }

    @Test
    @DisplayName("waits for the next time of its schedule after it failed too often, and then begins anew")
    void givesUp() {
        JobState failed = TOMORROW.toBuilder().failures(RETRIES).build().afterFailure(NOW, RETRIES);

        assertThat(failed).isEqualTo(TOMORROW).returns(false, JobState::isRetry);
    }

    @Test
    @DisplayName("does not wait for longer than until the next time of its schedule")
    void soonAnyway() {
        JobState soon = JobSamples.state("clean", NOW.plusSeconds(20));

        assertThat(soon.afterFailure(NOW, RETRIES).nextRunAt()).isEqualTo(NOW.plusSeconds(20));
    }

    static Stream<Arguments> onlyByHand() {
        return Stream.of(
                argumentSet("without a schedule", TOMORROW.toBuilder().cron(null).nextRunAt(null).build()),
                argumentSet("paused", TOMORROW.toBuilder().isEnabled(false).nextRunAt(null).build()));
    }

    @ParameterizedTest
    @MethodSource("onlyByHand")
    @DisplayName("does not run again by itself when only operators start it: ")
    void notByItself(JobState job) {
        assertThat(job.afterFailure(NOW, RETRIES)).isEqualTo(job);
    }

    @Test
    @DisplayName("forgets the failures after it worked")
    void works() {
        assertThat(TOMORROW.toBuilder().failures(3).build().afterSuccess()).isEqualTo(TOMORROW);
    }
}
