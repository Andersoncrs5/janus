package org.janus.shared.domain.client;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;

@Tag("unit")
@DisplayName("Network")
class NetworkTest {

    @ParameterizedTest
    @CsvSource({
            "203.0.113.7,    203.0.113.7,        true",
            "203.0.113.7,    203.0.113.8,        false",
            "203.0.113.0/24, 203.0.113.255,      true",
            "203.0.113.0/24, 203.0.114.0,        false",
            "10.0.0.0/9,     10.127.255.255,     true",
            "10.0.0.0/9,     10.128.0.0,         false",
            "0.0.0.0/0,      198.51.100.1,       true",
            "0.0.0.0/0,      2001:db8::1,        false",
            "2001:db8::/33,  2001:db8:7fff::1,   true",
            "2001:db8::/33,  2001:db8:8000::1,   false",
            "2001:DB8::1,    2001:db8:0:0::1,    true",
            "203.0.113.7,    ::ffff:203.0.113.7, true",
            "fe80::/10,      fe80::1%eth0,       true",
            "203.0.113.7,    unknown,            false",
            "0.0.0.0/0,      %203.0.113.7,       false",
            "::1,            0.0.0.1,            false",
            "203.0.113.7,    ,                   false"})
    @DisplayName("contains the addresses that start like it")
    void contains(String network, String address, boolean expected) {
        assertThat(Network.parse(network)).get()
                .returns(expected, it -> it.contains(address));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "", "example.org", "203.0.113", "203.0.113.256", "010.0.0.1", "203.0.113.0/33", "203.0.113.0/-1", "203.0.113.0/",
            "2001:db8::/129", "2001:db8::g", "[2001:db8::1]", "fe80::1%eth0", "::ffff:203.0.113.7", "203.0.113.7/24"})
    @DisplayName("is not a text that means something else, or more than one thing")
    void invalid(String text) {
        assertThat(Network.parse(text)).isEmpty();
    }
}
