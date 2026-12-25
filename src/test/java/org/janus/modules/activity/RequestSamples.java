package org.janus.modules.activity;

import org.janus.modules.activity.domain.request.RequestRecord;
import org.janus.shared.domain.client.Actor;
import org.janus.shared.domain.client.ClientInfo;

import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * Requests for the tests of the log of the requests.
 */
public final class RequestSamples {

    public static final OffsetDateTime NOW = OffsetDateTime.parse("2030-01-01T10:00:00.123456Z");
    public static final Actor ANA = new Actor(Actor.Type.USER, UUID.randomUUID(), UUID.randomUUID());

    private RequestSamples() {
    }

    public static RequestRecord.RequestRecordBuilder request() {
        return RequestRecord.builder()
                .occurredAt(NOW)
                .method("GET")
                .route("/v1/role/{id}")
                .path("/v1/role/7")
                .status(200)
                .millis(12)
                .actor(ANA)
                .client(new ClientInfo("203.0.113.9", "Firefox"))
                .traceId("0af7651916cd43dd8448eb211c80319c");
    }
}
