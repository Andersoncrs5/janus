package org.janus.modules.passkey.domain.event;

import org.janus.shared.domain.event.DomainEvent;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.UUID;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.arguments;

@Tag("unit")
@DisplayName("Events of the passkeys")
class PasskeyEventsTest {

    private static final UUID USER = UUID.randomUUID();
    private static final UUID PASSKEY = UUID.randomUUID();

    static Stream<Arguments> events() {
        return Stream.of(
                arguments(new PasskeyAdded(USER, PASSKEY), "user.passkey-added"),
                arguments(new PasskeyRemoved(USER, PASSKEY), "user.passkey-removed"));
    }

    @ParameterizedTest(name = "{1}")
    @MethodSource("events")
    @DisplayName("have a name that other systems rely on, and say whose they are")
    void names(DomainEvent event, String type) {
        assertThat(event)
                .returns(type, DomainEvent::type)
                .returns(USER.toString(), DomainEvent::subject);
    }
}
