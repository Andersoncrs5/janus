package org.janus.shared.domain.client;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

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

    @ParameterizedTest
    @CsvSource(nullValues = "null", value = {
            "203.0.113.9, 203.0.113.9",
            "::ffff:203.0.113.9, 203.0.113.9",
            "2001:db8:1:2:3:4:5:6, 2001:db8:1:2:0:0:0:0/64",
            "2001:db8:1:2::1, 2001:db8:1:2:0:0:0:0/64",
            "2001:db8:1:3::1, 2001:db8:1:3:0:0:0:0/64",
            "somewhere, somewhere",
            "null, unknown",
    })
    @DisplayName("tells the network of an address, because an IPv6 client has a whole /64 to choose from")
    void network(String ipAddress, String network) {
        assertThat(new ClientInfo(ipAddress, null).network()).isEqualTo(network);
    }
}
