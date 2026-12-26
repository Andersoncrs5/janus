package org.janus.support;

import io.quarkus.test.junit.QuarkusTestProfile;

import java.util.Map;

/**
 * An installation with the settings that ask for more than the default ones.
 */
public class StrictProfile implements QuarkusTestProfile {

    @Override
    public Map<String, String> getConfigOverrides() {
        return Map.of(
                "janus.api-docs.enabled", "false",
                "janus.security.login.require-verified-email", "true",
                "janus.rate-limits.caller.limit", "30");
    }
}
