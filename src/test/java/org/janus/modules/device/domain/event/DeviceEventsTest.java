package org.janus.modules.device.domain.event;

import org.janus.modules.device.domain.recognition.DevicePlatform;
import org.janus.modules.device.domain.recognition.DeviceSuspicion;
import org.janus.modules.identity.domain.event.UserEvent;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.time.OffsetDateTime;
import java.util.UUID;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.arguments;

@Tag("unit")
@DisplayName("The events of a device")
class DeviceEventsTest {

    private static final UUID USER = UUID.randomUUID();
    private static final UUID DEVICE = UUID.randomUUID();

    static Stream<Arguments> events() {
        return Stream.of(
                arguments("device.registered", new DeviceRegistered(USER, DEVICE, DevicePlatform.WEB)),
                arguments("device.trusted", new DeviceTrusted(USER, DEVICE, OffsetDateTime.now())),
                arguments("device.trust-ended", new DeviceTrustEnded(USER, DEVICE)),
                arguments("device.suspected", new DeviceSuspected(USER, DEVICE, DeviceSuspicion.COPIED_TOKEN)),
                arguments("device.revoked", new DeviceRevoked(USER, DEVICE)),
                arguments("device.forgotten", new DeviceForgotten(USER, DEVICE)));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("events")
    @DisplayName("have a name each, and are about the user")
    void names(String type, UserEvent event) {
        assertThat(event).returns(type, UserEvent::type).returns(USER.toString(), UserEvent::subject);
    }
}
