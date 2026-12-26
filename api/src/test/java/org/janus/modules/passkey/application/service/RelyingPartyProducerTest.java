package org.janus.modules.passkey.application.service;

import org.janus.modules.passkey.domain.ceremony.RelyingParty;
import org.janus.shared.infrastructure.properties.BrandProperties;
import org.janus.shared.infrastructure.properties.PasskeyProperties;
import org.janus.shared.infrastructure.properties.PublicAddressSamples;
import org.janus.support.ConfigMappings;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

@Tag("unit")
@DisplayName("RelyingParty")
class RelyingPartyProducerTest {

    private static RelyingParty relyingParty(Map<String, String> passkey) {
        return new RelyingPartyProducer().relyingParty(
                ConfigMappings.of(PasskeyProperties.class, passkey),
                PublicAddressSamples.address("https://id.janus.org:8443"),
                ConfigMappings.of(BrandProperties.class, Map.of("janus.brand.name", "My company")));
    }

    @Test
    @DisplayName("is the host of the issuer when nobody says otherwise")
    void fromIssuer() {
        assertThat(relyingParty(Map.of("janus.security.passkey.origins", "")))
                .returns("id.janus.org", RelyingParty::id)
                .returns("My company", RelyingParty::name)
                .returns(Set.of("https://id.janus.org:8443"), RelyingParty::origins);
    }

    @Test
    @DisplayName("can be a domain that several sites share")
    void configured() {
        assertThat(relyingParty(Map.of(
                "janus.security.passkey.relying-party-id", "janus.org",
                "janus.security.passkey.origins", "https://app.janus.org,android:apk-key-hash:abc")))
                .returns("janus.org", RelyingParty::id)
                .returns("My company", RelyingParty::name)
                .returns(Set.of("https://id.janus.org:8443", "https://app.janus.org", "android:apk-key-hash:abc"),
                        RelyingParty::origins);
    }
}
