package org.janus.shared.infrastructure.properties;

import io.smallrye.config.ConfigMapping;
import io.smallrye.config.WithDefault;

import java.time.Duration;
import java.util.Optional;
import java.util.Set;

@ConfigMapping(prefix = "janus.security.passkey")
public interface PasskeyProperties {

    /**
     * The domain that the passkeys belong to: the host of the issuer, when there is none here. The pages that use them
     * must be in it or in one of its subdomains, and all the passkeys stop working if it changes.
     */
    Optional<String> relyingPartyId();

    /**
     * The name that the browsers show.
     */
    @WithDefault("Janus")
    String relyingPartyName();

    /**
     * Where the pages and the applications that use passkeys are, besides the pages of the issuer.
     */
    Optional<Set<String>> origins();

    /**
     * How long the user has to answer the browser.
     */
    @WithDefault("PT5M")
    Duration timeout();

    @WithDefault("20")
    int maxPerUser();
}
