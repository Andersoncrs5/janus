package org.janus.shared.infrastructure.properties;

import io.smallrye.config.ConfigMapping;
import io.smallrye.config.WithDefault;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * The other systems where people may log in to get in here. One is off without a client id.
 */
@ConfigMapping(prefix = "janus.social")
public interface SocialProperties {

    Client google();

    Microsoft microsoft();

    Client linkedin();

    Gitlab gitlab();

    Apple apple();

    Github github();

    Client discord();

    Client facebook();

    Client x();

    /**
     * Any OpenID provider, by the name that it has in the addresses of Janus. It never changes: people are known by it.
     */
    Map<String, OpenId> oidc();

    /**
     * What Janus is at a provider, where somebody registered it.
     */
    interface Client {

        Optional<String> clientId();

        Optional<String> clientSecret();
    }

    interface Microsoft extends Client {

        /**
         * The id or a domain of a company, or {@code common} for everybody.
         */
        @WithDefault("common")
        String tenant();
    }

    interface Gitlab extends Client {

        /**
         * Another one for a GitLab of your own.
         */
        @WithDefault("https://gitlab.com")
        String address();
    }

    /**
     * It has a key in place of a secret.
     */
    interface Apple {

        /**
         * The "Services ID".
         */
        Optional<String> clientId();

        Optional<String> teamId();

        Optional<String> keyId();

        /**
         * The text of the .p8 file.
         */
        Optional<String> privateKey();
    }

    interface Github extends Client {

        /**
         * Another one for a GitHub Enterprise Server.
         */
        @WithDefault("https://github.com")
        String address();
    }

    interface OpenId extends Client {

        /**
         * What people read on the button.
         */
        String name();

        String issuer();

        @WithDefault("openid,email,profile")
        List<String> scopes();
    }
}
