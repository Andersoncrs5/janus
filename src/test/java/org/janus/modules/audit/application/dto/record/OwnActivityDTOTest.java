package org.janus.modules.audit.application.dto.record;

import org.janus.modules.audit.domain.record.AuditRecord;
import org.janus.shared.domain.client.Actor;
import org.janus.shared.domain.client.ClientInfo;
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
@DisplayName("OwnActivityDTO")
class OwnActivityDTOTest {

    private static final UUID ME = UUID.randomUUID();
    private static final UUID SOMEBODY = UUID.randomUUID();
    private static final ClientInfo CLIENT = new ClientInfo("203.0.113.9", "Firefox");

    static Stream<Arguments> actors() {
        return Stream.of(
                arguments(Actor.Type.USER, ME, OwnActivityDTO.By.YOU, CLIENT.ipAddress()),
                arguments(Actor.Type.API_KEY, ME, OwnActivityDTO.By.YOUR_KEY, CLIENT.ipAddress()),
                arguments(Actor.Type.ANONYMOUS, null, OwnActivityDTO.By.UNKNOWN, CLIENT.ipAddress()),
                arguments(Actor.Type.SYSTEM, null, OwnActivityDTO.By.SYSTEM, CLIENT.ipAddress()),
                arguments(Actor.Type.USER, SOMEBODY, OwnActivityDTO.By.OPERATOR, null),
                arguments(Actor.Type.API_KEY, SOMEBODY, OwnActivityDTO.By.OPERATOR, null),
                arguments(Actor.Type.APPLICATION, SOMEBODY, OwnActivityDTO.By.APPLICATION, null),
                arguments(Actor.Type.DELEGATED, ME, OwnActivityDTO.By.APPLICATION, null));
    }

    @ParameterizedTest
    @MethodSource("actors")
    @DisplayName("tells users who did it, without saying which operator nor from where")
    void by(Actor.Type type, UUID actor, OwnActivityDTO.By by, String address) {
        AuditRecord record = AuditRecord.builder().id(1L)
                .event("user.updated").actor(new Actor(type, actor, null)).client(CLIENT).build();

        assertThat(OwnActivityDTO.of(record, ME))
                .returns(by, OwnActivityDTO::by)
                .returns(address, OwnActivityDTO::ipAddress);
    }
}
