package org.janus.modules.reliability.domain.command;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.Duration;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

@Tag("unit")
@DisplayName("CommandTopics")
class CommandTopicsTest {

    private final CommandTopics topics =
            new CommandTopics(List.of("commands.retry_10000", "commands.retry_60000"), "commands.dlt");

    @ParameterizedTest(name = "{0}: {1}")
    @CsvSource({"commands, 0", "commands.retry_10000, 1", "commands.retry_60000, 2"})
    @DisplayName("tell from the topic how often a command waited: ")
    void waits(String topic, int waits) {
        assertThat(topics.waitsIn(topic)).isEqualTo(waits);
    }

    @Test
    @DisplayName("have a place for each wait, and its name says how long it is")
    void places() {
        assertThat(topics.nameOf(1)).isEqualTo("commands.retry_10000");
        assertThat(topics.lengthOf(1)).isEqualTo(Duration.ofSeconds(10));
        assertThat(topics.nameOf(2)).isEqualTo("commands.retry_60000");
        assertThat(topics.lengthOf(2)).isEqualTo(Duration.ofMinutes(1));
        assertThat(topics.hasWait(2)).isTrue();
        assertThat(topics.hasWait(3)).isFalse();
    }

    @ParameterizedTest
    @ValueSource(strings = {"commands.retry", "commands.retry_", "commands.retry_10s", "10000", "commands.retry_-1"})
    @DisplayName("do not take a name that does not say how long the wait is: ")
    void nameless(String topic) {
        assertThatIllegalArgumentException().isThrownBy(() -> new CommandTopics(List.of(topic), "commands.dlt"))
                .withMessage("COMMANDS_RETRY_TOPICS: %s must end with _ and the milliseconds to wait", topic);
    }

    @Test
    @DisplayName("need at least one place to wait")
    void none() {
        assertThatIllegalArgumentException().isThrownBy(() -> new CommandTopics(List.of(), "commands.dlt"))
                .withMessage("COMMANDS_RETRY_TOPICS needs at least one topic");
    }
}
