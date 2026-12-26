package org.janus.shared.infrastructure.properties;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@Tag("unit")
@DisplayName("PublicAddress")
class PublicAddressTest {

    @ParameterizedTest
    @CsvSource({
            "https://id.example.com,      https://id.example.com, id.example.com, true",
            "https://id.example.com:8443, https://id.example.com:8443, id.example.com, true",
            "http://localhost:8080,       http://localhost:8080, localhost, false",
    })
    @DisplayName("tells where people and other systems find this installation")
    void parts(String issuer, String origin, String host, boolean encrypted) {
        assertThat(PublicAddressSamples.address(issuer))
                .returns(origin, PublicAddress::origin)
                .returns(host, PublicAddress::host)
                .returns(encrypted, PublicAddress::isEncrypted)
                .returns(origin + "/login", address -> address.of("/login"));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "id.example.com",
            "ftp://id.example.com",
            "https://id.example.com/",
            "https://id.example.com/janus",
            "https://id.example.com?tenant=1",
            "https://id.example.com#here",
            "https://user@id.example.com",
            "https://",
            "not an address"})
    @DisplayName("does not let the application start with something that is not the address of a site")
    void wrong(String issuer) {
        assertThatThrownBy(() -> PublicAddressSamples.address(issuer))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContainingAll("JANUS_ISSUER", "https://id.example.com", issuer);
    }
}
