package org.janus.modules.job.domain;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;

@Tag("unit")
@DisplayName("CronSchedule")
class CronScheduleTest {

    private static final OffsetDateTime NOON = OffsetDateTime.parse("2030-01-01T12:00:00Z");

    @Test
    @DisplayName("knows when it is time again")
    void next() {
        CronSchedule night = CronSchedule.of("0 20 3 * * ?");

        assertThat(night.next(NOON, ZoneOffset.UTC)).isEqualTo("2030-01-02T03:20:00Z");
        assertThat(night.next(OffsetDateTime.parse("2030-01-02T03:20:00Z"), ZoneOffset.UTC))
                .isEqualTo("2030-01-03T03:20:00Z");
    }

    @Test
    @DisplayName("means the hours of the time zone")
    void zone() {
        assertThat(CronSchedule.of("0 20 3 * * ?").next(NOON, ZoneId.of("America/Sao_Paulo")))
                .isEqualTo("2030-01-02T06:20:00Z");
    }

    @Test
    @DisplayName("may never come")
    void never() {
        assertThat(CronSchedule.of("0 0 0 1 1 ? 2020").next(NOON, ZoneOffset.UTC)).isNull();
    }

    static Stream<Arguments> wrong() {
        String example = "must be a cron expression such as 0 20 3 * * ?, which is every day at 03:20";
        return Stream.of(
                argumentSet("nothing", "", example),
                argumentSet("words", "every night", example),
                argumentSet("a day that does not exist", "0 0 0 32 * ?", example),
                argumentSet("five fields", "20 3 * * *", example),
                argumentSet("every second", "* * * * * ?", "must not run more often than once a minute"),
                argumentSet("twice a minute", "0/30 * * * * ?", "must not run more often than once a minute"));
    }

    @ParameterizedTest
    @MethodSource("wrong")
    @DisplayName("is not")
    void refuses(String cron, String why) {
        assertThatThrownBy(() -> CronSchedule.of(cron)).isInstanceOf(IllegalArgumentException.class).hasMessage(why);
    }

    @Test
    @DisplayName("may be once a minute")
    void everyMinute() {
        assertThat(CronSchedule.of("0 * * * * ?").next(NOON, ZoneOffset.UTC)).isEqualTo("2030-01-01T12:01:00Z");
    }
}
