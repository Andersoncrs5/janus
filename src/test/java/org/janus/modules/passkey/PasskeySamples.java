package org.janus.modules.passkey;

import org.janus.modules.passkey.application.service.RelyingPartyProducer;
import org.janus.modules.passkey.domain.ceremony.RelyingParty;
import org.janus.shared.infrastructure.properties.BrandProperties;
import org.janus.shared.infrastructure.properties.PasskeyProperties;
import org.janus.shared.infrastructure.properties.PublicAddressSamples;
import org.janus.support.ConfigMappings;

import java.util.Map;

public final class PasskeySamples {

    private PasskeySamples() {
    }

    /**
     * @return who the passkeys of an installation with no other settings are for
     */
    public static RelyingParty relyingParty(String issuer) {
        return new RelyingPartyProducer().relyingParty(
                ConfigMappings.of(PasskeyProperties.class, Map.of()),
                PublicAddressSamples.address(issuer),
                ConfigMappings.of(BrandProperties.class, Map.of()));
    }
}
