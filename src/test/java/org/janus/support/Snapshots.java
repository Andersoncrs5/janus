package org.janus.support;

import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.json.JsonMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.janus.shared.infrastructure.json.ChangeFinder;
import org.janus.shared.infrastructure.json.JsonCodec;

/**
 * What the tests without Quarkus need to compare records as the application does.
 */
public final class Snapshots {

    private Snapshots() {
    }

    public static JsonCodec json() {
        return new JsonCodec(JsonMapper.builder()
                .addModule(new JavaTimeModule())
                .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS)
                .build());
    }

    public static ChangeFinder changeFinder() {
        return new ChangeFinder(json());
    }
}
