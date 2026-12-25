package org.janus.modules.apikey.domain.key;

import org.janus.shared.domain.security.SecretTokens;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

@Tag("unit")
@DisplayName("ApiKeySecret")
class ApiKeySecretTest {

    @Test
    @DisplayName("is read again only as it was written")
    void parses() {
        ApiKeySecret secret = ApiKeySecret.generate();

        assertThat(secret.text()).matches("janus_[0-9A-Za-z]{42}");
        assertThat(ApiKeySecret.parse(secret.text())).contains(secret);
        assertThat(ApiKeySecret.parse(secret.text() + "a")).isEmpty();
        assertThat(ApiKeySecret.looksLikeOne(secret.text() + "a")).isTrue();
        assertThat(ApiKeySecret.looksLikeOne("eyJhbGciOiJSUzI1NiJ9.e30.c2ln")).isFalse();
    }

    @Test
    @DisplayName("is recognized by how it starts, and does not get into the log")
    void start() {
        ApiKeySecret secret = ApiKeySecret.generate();

        assertThat(secret.start()).hasSize(10).isEqualTo(secret.text().substring(0, 10));
        assertThat(secret).hasToString(secret.start() + "…");
        assertThat(secret.hash()).isEqualTo(SecretTokens.hash(secret.text()));
    }
}
