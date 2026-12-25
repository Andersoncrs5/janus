package org.janus.shared.infrastructure.json;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@Tag("unit")
@DisplayName("JsonCodec")
class JsonCodecTest {

    private record Door(String name, int locks) {
    }

    private record Loop(String name) {
        public Loop getSelf() {
            return this;
        }
    }

    private final JsonCodec json = new JsonCodec(new ObjectMapper());

    @Test
    @DisplayName("reads what it wrote")
    void roundTrip() {
        String text = json.write(new Door("front", 2));

        assertThat(text).isEqualTo("{\"name\":\"front\",\"locks\":2}");
        assertThat(json.read(text, Door.class)).isEqualTo(new Door("front", 2));
    }

    @Test
    @DisplayName("takes what cannot be written or read for an error of the application, and does not repeat the text")
    void errors() {
        assertThatThrownBy(() -> json.write(new Loop("endless")))
                .isInstanceOf(IllegalStateException.class).hasMessage("Loop cannot be written as JSON");
        assertThatThrownBy(() -> json.read("a secret", Door.class))
                .isInstanceOf(IllegalStateException.class).hasMessage("Door cannot be read from JSON")
                .hasStackTraceContaining("JsonParseException");
    }
}
