package org.janus.modules.identity.adapter.out.mail;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;

@Tag("unit")
@DisplayName("Words")
class WordsTest {

    @ParameterizedTest
    @CsvSource({"PT1M, 1 minute", "PT30M, 30 minutes", "PT1H, 1 hour", "PT90M, 90 minutes", "PT24H, 1 day", "P7D, 7 days"})
    @DisplayName("say how long something takes")
    void durations(Duration duration, String words) {
        assertThat(Words.of(duration)).isEqualTo(words);
    }
}
