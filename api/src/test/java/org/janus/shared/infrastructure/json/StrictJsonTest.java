package org.janus.shared.infrastructure.json;

import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import org.janus.shared.domain.result.FieldError;
import org.janus.shared.domain.result.Result;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;

@QuarkusTest
@Tag("integration")
@DisplayName("StrictJson")
class StrictJsonTest {

    enum Color { RED, BLUE }

    record Inner(String name) {
    }

    record Input(String text, Boolean yes, Integer number, UUID id, OffsetDateTime time, Color color, Inner inner,
                 List<Inner> list) {
    }

    @Inject
    StrictJson json;

    @Inject
    JsonCodec own;

    @Test
    @DisplayName("reads what is exactly as it should be")
    void reads() {
        assertThat(json.read("""
                {"text": "a", "yes": true, "number": 1, "id": "7f1f9c1e-8a51-4b5b-9d6c-0a1b2c3d4e5f",
                 "time": "2030-01-01T00:00:00Z", "color": "BLUE", "inner": {"name": null}, "list": []}""",
                Input.class).getData())
                .isEqualTo(new Input("a", true, 1, UUID.fromString("7f1f9c1e-8a51-4b5b-9d6c-0a1b2c3d4e5f"),
                        OffsetDateTime.parse("2030-01-01T00:00:00Z"), Color.BLUE, new Inner(null), List.of()));
    }

    static Stream<Arguments> fields() {
        return Stream.of(
                argumentSet("a field that does not exist", "{\"txet\": \"a\"}", "txet", "does not exist"),
                argumentSet("one inside another", "{\"inner\": {\"nmae\": \"a\"}}", "inner.nmae", "does not exist"),
                argumentSet("one in a list", "{\"list\": [{\"name\": 1}]}", "list.name", "Invalid value"),
                argumentSet("a number as a text", "{\"text\": 1}", "text", "Invalid value"),
                argumentSet("a boolean as a text", "{\"text\": true}", "text", "Invalid value"),
                argumentSet("a text as a boolean", "{\"yes\": \"true\"}", "yes", "Invalid value"),
                argumentSet("a number as a boolean", "{\"yes\": 1}", "yes", "Invalid value"),
                argumentSet("a text as a number", "{\"number\": \"1\"}", "number", "Invalid value"),
                argumentSet("a part of a number", "{\"number\": 1.5}", "number", "Invalid value"),
                argumentSet("no id", "{\"id\": \"\"}", "id", "Invalid value"),
                argumentSet("half an id", "{\"id\": \"7f1f\"}", "id", "Invalid value"),
                argumentSet("no time", "{\"time\": \"\"}", "time", "Invalid value"),
                argumentSet("a time of a computer", "{\"time\": 1893456000}", "time", "Invalid value"),
                argumentSet("a time without a zone", "{\"time\": \"2030-01-01T00:00:00\"}", "time", "Invalid value"),
                argumentSet("another constant", "{\"color\": \"GREEN\"}", "color", "Invalid value"),
                argumentSet("the place of a constant", "{\"color\": 0}", "color", "Invalid value"),
                argumentSet("the place of a constant as a text", "{\"color\": \"0\"}", "color", "Invalid value"),
                argumentSet("no constant", "{\"color\": \"\"}", "color", "Invalid value"));
    }

    @ParameterizedTest
    @MethodSource("fields")
    @DisplayName("says which field is wrong: ")
    void wrongField(String text, String field, String message) {
        assertThat(json.read(text, Input.class))
                .returns(400, Result::getStatus)
                .returns("The JSON has an invalid value", Result::getError)
                .returns(List.of(new FieldError(field, message)), Result::getFieldErrors);
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "null", "[]", "\"text\"", "{", "{\"text\": \"a\"} {}", "{\"text\": \"a\", \"text\": \"b\"}"})
    @DisplayName("refuses what is no JSON object, or more than one: ")
    void noObject(String text) {
        assertThat(json.read(text, Input.class))
                .returns(400, Result::getStatus)
                .returns(List.of(), Result::getFieldErrors);
    }

    @Test
    @DisplayName("is not for what Janus wrote itself, which another version may have written")
    void ownJson() {
        assertThat(own.read("{\"text\": \"a\", \"of the next version\": 1}", Input.class).text()).isEqualTo("a");
    }
}
