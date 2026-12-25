package org.janus.shared.infrastructure.properties;

import io.smallrye.config.ConfigMapping;
import io.smallrye.config.WithDefault;

/**
 * How another system looks after the users.
 */
@ConfigMapping(prefix = "janus.scim")
public interface ScimProperties {

    /**
     * Whether the other system makes sure that the e-mails are of the users, so that nobody has to confirm them.
     */
    @WithDefault("false")
    boolean trustedEmails();
}
