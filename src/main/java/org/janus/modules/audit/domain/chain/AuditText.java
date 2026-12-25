package org.janus.modules.audit.domain.chain;

import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.fasterxml.jackson.databind.util.RawValue;
import jakarta.annotation.Nullable;
import org.janus.modules.audit.domain.record.AuditRecord;

/**
 * Writes a record as one line of JSON, always with the same fields in the same order and without the ones that have no
 * value. The signatures and the hashes come from this text, so it can never change.
 */
public final class AuditText {

    private AuditText() {
    }

    /**
     * @return what the application signs
     */
    public static String of(AuditRecord record) {
        return fill(JsonNodeFactory.instance.objectNode(), record).toString();
    }

    /**
     * @return what the hash of the record in its place comes from
     */
    public static String of(AuditRecord record, ChainPlace previous) {
        ObjectNode text = JsonNodeFactory.instance.objectNode().put("position", previous.position() + 1);
        put(text, "previousHash", previous.hash());
        return fill(text, record).toString();
    }

    private static ObjectNode fill(ObjectNode text, AuditRecord record) {
        put(text, "occurredAt", record.occurredAt().toInstant());
        put(text, "event", record.event());
        put(text, "outcome", record.outcome());
        put(text, "actorType", record.actor().type());
        put(text, "actorId", record.actor().id());
        put(text, "credentialId", record.actor().credentialId());
        put(text, "actingAs", record.actor().actingAs());
        put(text, "subject", record.subject());
        if (record.client() != null) {
            put(text, "ipAddress", record.client().ipAddress());
            put(text, "userAgent", record.client().userAgent());
        }
        put(text, "traceId", record.traceId());
        return text.putRawValue("data", new RawValue(record.data()));
    }

    private static void put(ObjectNode text, String name, @Nullable Object value) {
        if (value != null) {
            text.put(name, value.toString());
        }
    }
}
