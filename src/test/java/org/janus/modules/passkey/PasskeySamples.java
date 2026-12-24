package org.janus.modules.passkey;

import org.janus.modules.passkey.application.service.passkey.RelyingParty;
import org.janus.shared.infrastructure.properties.BrandProperties;
import org.janus.shared.infrastructure.properties.PasskeyProperties;
import org.janus.shared.infrastructure.properties.TokenProperties;
import org.janus.support.ConfigMappings;

import java.util.Map;

public final class PasskeySamples {

    private PasskeySamples() {
    }

    /**
     * @return who the passkeys of an installation with no other settings are for
     */
    public static RelyingParty relyingParty(String issuer) {
        return new RelyingParty(
                ConfigMappings.of(PasskeyProperties.class, Map.of()),
                ConfigMappings.of(TokenProperties.class, Map.of("janus.security.token.issuer", issuer)),
                ConfigMappings.of(BrandProperties.class, Map.of()));
    }
}
