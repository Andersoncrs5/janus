package org.janus.shared.domain.client;

import org.janus.shared.domain.security.Caller;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@Tag("unit")
@DisplayName("Actor")
class ActorTest {

    private static final ClientInfo CLIENT = new ClientInfo("203.0.113.9", "Firefox");

    @ParameterizedTest
    @CsvSource({"SESSION, USER", "API_KEY, API_KEY", "DELEGATED, DELEGATED"})
    @DisplayName("is the user who makes the request, or whose key or application does")
    void user(Caller.Type type, Actor.Type expected) {
        Caller caller = Caller.builder()
                .type(type).userId(UUID.randomUUID()).credentialId(UUID.randomUUID()).build();

        assertThat(Actor.of(new Provenance(caller, CLIENT, null)))
                .isEqualTo(new Actor(expected, caller.userId(), caller.credentialId()));
    }

    @Test
    @DisplayName("is the application that makes the request for itself, with the secret that it used")
    void application() {
        Caller caller = Caller.builder().type(Caller.Type.APPLICATION)
                .applicationId(UUID.randomUUID()).credentialId(UUID.randomUUID()).build();

        assertThat(Actor.of(new Provenance(caller, CLIENT, null)))
                .isEqualTo(new Actor(Actor.Type.APPLICATION, caller.applicationId(), caller.credentialId()));
    }

    @Test
    @DisplayName("is nobody known in a public endpoint, and Janus itself when there is no request")
    void nobody() {
        assertThat(Actor.of(new Provenance(null, CLIENT, null))).isEqualTo(new Actor(Actor.Type.ANONYMOUS, null, null));
        assertThat(Actor.of(new Provenance(null, null, null))).isEqualTo(new Actor(Actor.Type.SYSTEM, null, null));
    }

    @Test
    @DisplayName("has a name for the log")
    void name() {
        UUID ana = UUID.randomUUID();

        assertThat(new Actor(Actor.Type.API_KEY, ana, UUID.randomUUID()).name()).isEqualTo("API_KEY:" + ana);
        assertThat(new Actor(Actor.Type.SYSTEM, null, null).name()).isEqualTo("SYSTEM");
    }

    @Test
    @DisplayName("is the operator, and not the user in whose place they act")
    void operator() {
        Caller caller = Caller.builder().type(Caller.Type.SESSION).userId(UUID.randomUUID())
                .operatorId(UUID.randomUUID()).credentialId(UUID.randomUUID()).build();

        Actor actor = Actor.of(new Provenance(caller, CLIENT, null));

        assertThat(actor).isEqualTo(new Actor(
                Actor.Type.OPERATOR, caller.operatorId(), caller.credentialId(), caller.userId()));
        assertThat(actor.name()).isEqualTo("OPERATOR:%s as USER:%s".formatted(caller.operatorId(), caller.userId()));
    }
}
