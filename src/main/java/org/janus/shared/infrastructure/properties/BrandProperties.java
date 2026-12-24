package org.janus.shared.infrastructure.properties;

import io.smallrye.config.ConfigMapping;
import io.smallrye.config.WithDefault;

@ConfigMapping(prefix = "janus.brand")
public interface BrandProperties {

    /**
     * The name that the users know this by. The e-mails, the authenticator apps and the browsers show it.
     */
    @WithDefault("Janus")
    String name();
}
