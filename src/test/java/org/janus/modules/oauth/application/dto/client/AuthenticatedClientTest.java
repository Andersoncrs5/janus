package org.janus.modules.oauth.application.dto.client;

import org.janus.modules.oauth.OAuthClientSamples;
import org.janus.modules.oauth.domain.entity.OAuthClientEntity;
import org.janus.shared.domain.security.Caller;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.UUID;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;

@Tag("unit")
@DisplayName("AuthenticatedClient")
class AuthenticatedClientTest {

    static Stream<Arguments> secrets() {
        return Stream.of(
                argumentSet("with a secret", UUID.randomUUID()),
                argumentSet("that only says who it is", (UUID) null));
    }

    @ParameterizedTest
    @MethodSource("secrets")
    @DisplayName("acts for itself, and may do nothing in the API of Janus with this alone")
    void caller(UUID secretId) {
        OAuthClientEntity client = OAuthClientSamples.webApp().id(UUID.randomUUID()).build();

        assertThat(new AuthenticatedClient(client, secretId).toCaller()).isEqualTo(Caller.builder()
                .type(Caller.Type.APPLICATION).applicationId(client.getId()).credentialId(secretId).build());
    }
}
