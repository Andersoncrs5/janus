package org.janus.modules.reliability.application.service.command;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.Nullable;
import jakarta.validation.Validation;
import jakarta.validation.ValidatorFactory;
import org.janus.modules.reliability.domain.command.Command;
import org.janus.shared.domain.result.Result;
import org.janus.shared.infrastructure.json.JsonCodec;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.janus.modules.reliability.CommandSamples.message;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;

@Tag("unit")
@DisplayName("CommandReader")
class CommandReaderTest {

    private static final ValidatorFactory VALIDATORS = Validation.buildDefaultValidatorFactory();

    private final CommandReader reader = new CommandReader(new JsonCodec(new ObjectMapper()
            .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false)), VALIDATORS.getValidator());

    @AfterAll
    static void close() {
        VALIDATORS.close();
    }

    @Test
    @DisplayName("takes what matters out of a CloudEvent")
    void reads() {
        assertThat(reader.read(message("order-1", "org.janus.door.open", "{\"wide\": true}")).getData()).isEqualTo(
                new Command("order-1", "https://shop.example.org", "door.open", "{\"wide\":true}"));
    }

    static Stream<Arguments> bad() {
        String good = message("1", "org.janus.door.open", "{}");
        return Stream.of(
                argumentSet("no JSON", "open the door!", "The message is no CloudEvent in JSON"),
                argumentSet("nothing", null, "The message is no CloudEvent in JSON"),
                argumentSet("the word null", "null", "The message is no CloudEvent in JSON"),
                argumentSet("a list", "[]", "The message is no CloudEvent in JSON"),
                argumentSet("another version", good.replace("\"1.0\"", "\"2.0\""), "specversion"),
                argumentSet("no id", good.replace("\"id\": \"1\"", "\"id\": \" \""), "id"),
                argumentSet("a long id", good.replace("\"id\": \"1\"", "\"id\": \"" + "1".repeat(201) + "\""), "id"),
                argumentSet("no source", good.replace("https://shop.example.org", ""), "source"),
                argumentSet("the type of somebody else", good.replace("org.janus.", "com.example."), "type"),
                argumentSet("no data", good.replace("\"data\": {}", "\"other\": {}"), "data"),
                argumentSet("data that is no object", good.replace("\"data\": {}", "\"data\": \"x\""),
                        "The message is no CloudEvent in JSON"));
    }

    @ParameterizedTest
    @MethodSource("bad")
    @DisplayName("says what is wrong with a message that has")
    void refuses(@Nullable String message, String problem) {
        Result<Command> command = reader.read(message);

        assertThat(command.isFailure()).isTrue();
        assertThat(Refusals.reasonOf(command)).contains(problem);
    }
}
