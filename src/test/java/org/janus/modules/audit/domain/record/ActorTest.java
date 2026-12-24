package org.janus.modules.audit.domain.record;

import org.janus.shared.domain.client.ClientInfo;
import org.janus.shared.domain.client.Provenance;
import org.janus.shared.domain.security.Caller;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Actor")
class ActorTest {

    private static final ClientInfo CLIENT = new ClientInfo("203.0.113.9", "Firefox");

    @Test
    @DisplayName("is the user who makes the request")
    void user() {
        Caller caller = Caller.builder()
                .type(Caller.Type.SESSION).userId(UUID.randomUUID()).credentialId(UUID.randomUUID()).build();

        assertThat(Actor.of(new Provenance(caller, CLIENT, null)))
                .isEqualTo(new Actor(Actor.Type.USER, caller.userId(), caller.credentialId()));
    }

    @Test
    @DisplayName("is nobody known in a public endpoint, and the application itself when there is no request")
    void nobody() {
        assertThat(Actor.of(new Provenance(null, CLIENT, null))).isEqualTo(new Actor(Actor.Type.ANONYMOUS, null, null));
        assertThat(Actor.of(new Provenance(null, null, null))).isEqualTo(new Actor(Actor.Type.SYSTEM, null, null));
    }
}
