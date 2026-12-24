package org.janus.shared.infrastructure.properties;

import io.smallrye.config.ConfigMapping;
import io.smallrye.config.WithDefault;

import java.util.Optional;

@ConfigMapping(prefix = "janus.registration")
public interface RegistrationProperties {

    /**
     * Whether people may create their own accounts.
     */
    @WithDefault("true")
    boolean enabled();

    /**
     * Slug of the role that a new account starts with. None when it is not set.
     */
    Optional<String> defaultRole();
}
