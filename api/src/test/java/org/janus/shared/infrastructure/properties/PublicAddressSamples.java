package org.janus.shared.infrastructure.properties;

import org.janus.support.ConfigMappings;

import java.util.Map;

public final class PublicAddressSamples {

    private PublicAddressSamples() {
    }

    public static PublicAddress address(String issuer) {
        return new PublicAddress(
                ConfigMappings.of(TokenProperties.class, Map.of("janus.security.token.issuer", issuer)));
    }
}
