package org.janus.support;

import io.quarkus.test.junit.QuarkusTestProfile;

import java.util.Map;

/**
 * Another system reaches the users.
 */
public class NotifyProfile implements QuarkusTestProfile {

    @Override
    public Map<String, String> getConfigOverrides() {
        return Map.of("janus.notify.enabled", "true");
    }
}
