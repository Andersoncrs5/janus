package org.janus.modules.keys.domain.event;

import org.janus.shared.domain.event.DomainEvent;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.arguments;

@Tag("unit")
@DisplayName("Events of the signing keys")
class SigningKeyEventTest {

    static Stream<Arguments> events() {
        return Stream.of(
                arguments(new SigningKeyCreated("a-key"), "signing-key.created"),
                arguments(new SigningKeyRevoked("a-key"), "signing-key.revoked"));
    }

    @ParameterizedTest(name = "{1}")
    @MethodSource("events")
    @DisplayName("have a name that other systems rely on, and say which key it is")
    void names(DomainEvent event, String type) {
        assertThat(event)
                .returns(type, DomainEvent::type)
                .returns("a-key", DomainEvent::subject);
    }
}
