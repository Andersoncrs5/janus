package org.janus.shared.infrastructure.properties;

import io.smallrye.config.ConfigMapping;
import io.smallrye.config.WithDefault;

/**
 * The description of the API: the document, and the pages of Scalar and of Swagger UI.
 */
@ConfigMapping(prefix = "janus.api-docs")
public interface ApiDocsProperties {

    /**
     * Whether anybody may read it. It tells nothing about the data.
     */
    @WithDefault("true")
    boolean enabled();
}
