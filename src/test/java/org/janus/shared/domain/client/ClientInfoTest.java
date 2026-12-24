package org.janus.shared.domain.client;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("ClientInfo")
class ClientInfoTest {

    @Test
    @DisplayName("treats a blank user agent as none, trims and cuts the others")
    void normalizesUserAgent() {
        assertThat(new ClientInfo("10.0.0.7", "  ").userAgent()).isNull();
        assertThat(new ClientInfo("10.0.0.7", null).userAgent()).isNull();
        assertThat(new ClientInfo("10.0.0.7", " Firefox ").userAgent()).isEqualTo("Firefox");
        assertThat(new ClientInfo("10.0.0.7", "x".repeat(600)).userAgent()).hasSize(512);
    }
}
