package org.janus.modules.reliability.adapter.out.messaging;

import com.fasterxml.jackson.annotation.JsonRawValue;
import org.janus.modules.reliability.domain.outbox.OutboxEvent;

import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * An event in the format that other systems know: CloudEvents 1.0, structured mode.
 */
record CloudEvent(
        String specversion,
        UUID id,
        String source,
        String type,
        String subject,
        OffsetDateTime time,
        String datacontenttype,
        @JsonRawValue String data
) {

    static final String CONTENT_TYPE = "application/cloudevents+json; charset=UTF-8";

    private static final String PREFIX = "org.janus.";

    static CloudEvent of(OutboxEvent event, String source) {
        return new CloudEvent("1.0", event.id(), source, PREFIX + event.type(), event.subject(),
                event.occurredAt(), "application/json", event.data());
    }
}
