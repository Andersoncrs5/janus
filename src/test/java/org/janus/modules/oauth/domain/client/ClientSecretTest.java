package org.janus.modules.oauth.domain.client;

import org.janus.shared.domain.security.SecretTokens;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

@Tag("unit")
@DisplayName("ClientSecret")
class ClientSecretTest {

    @Test
    @DisplayName("is read again only as it was written")
    void parses() {
        ClientSecret secret = ClientSecret.generate();

        assertThat(secret.text()).matches("janus_client_[0-9A-Za-z]{42}");
        assertThat(ClientSecret.parse(secret.text())).contains(secret);
        assertThat(ClientSecret.parse(secret.text() + "a")).isEmpty();
    }

    @Test
    @DisplayName("is recognized by how it starts, and does not get into the log")
    void start() {
        ClientSecret secret = ClientSecret.generate();

        assertThat(secret.start()).hasSize(17).isEqualTo(secret.text().substring(0, 17));
        assertThat(secret).hasToString(secret.start() + "…");
        assertThat(secret.hash()).isEqualTo(SecretTokens.hash(secret.text()));
    }
}
