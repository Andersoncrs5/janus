package org.janus.modules.reliability.application.service.outbox;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.reliability.domain.outbox.OutboxEvent;
import org.janus.shared.domain.security.SecretCipherPort;
import org.janus.shared.infrastructure.json.JsonCodec;

import java.util.UUID;

/**
 * Keeps what the messages say from who reads the database. In JSON, an event is an object, and a sealed message is a
 * text.
 */
@ApplicationScoped
@RequiredArgsConstructor
public class SealedMessages {

    private static final String TEXT = "\"";

    private final SecretCipherPort cipher;
    private final JsonCodec json;

    String seal(UUID id, Object content) {
        return json.write(cipher.encrypt(json.write(content), purposeOf(id)));
    }

    /**
     * @return the event itself when it is not sealed
     * @throws IllegalStateException when nobody can read it anymore
     */
    OutboxEvent open(OutboxEvent event) {
        return event.data().startsWith(TEXT) ? event.toBuilder().data(read(event)).build() : event;
    }

    private String read(OutboxEvent event) {
        return cipher.decrypt(json.read(event.data(), String.class), purposeOf(event.id()));
    }

    private static String purposeOf(UUID id) {
        return "outbox:" + id;
    }
}
