package org.janus.support;

import io.quarkus.test.junit.QuarkusTestProfile;

import java.util.Map;

/**
 * An installation whose instances count the requests together, in a Redis.
 */
public class RedisProfile implements QuarkusTestProfile {

    @Override
    public Map<String, String> getConfigOverrides() {
        return Map.of(
                "quarkus.redis.devservices.enabled", "true",
                "quarkus.redis.devservices.image-name", "redis:8-alpine",
                "janus.rate-limits.caller.limit", "30",
                // A busy machine, such as one that runs all the tests at once, may take longer than a server does
                "janus.rate-limits.shared.timeout", "PT1S");
    }
}
