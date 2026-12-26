package org.janus.shared.infrastructure.properties;

import io.smallrye.config.ConfigMapping;
import io.smallrye.config.WithDefault;

import java.util.List;

/**
 * What becomes of the requests that Janus answered.
 */
@ConfigMapping(prefix = "janus.request-log")
public interface RequestLogProperties {

    /**
     * Whether the log of the application has a line for each one.
     */
    @WithDefault("true")
    boolean lines();

    /**
     * Whether the database keeps them, for {@code GET /v1/request-log}.
     */
    @WithDefault("true")
    boolean save();

    /**
     * How the paths start that nobody wants to see, because machines ask for them all day.
     */
    @WithDefault("/q/,/.well-known/")
    List<String> skip();
}
