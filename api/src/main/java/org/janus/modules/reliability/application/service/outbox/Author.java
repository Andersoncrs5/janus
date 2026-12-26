package org.janus.modules.reliability.application.service.outbox;

import com.fasterxml.jackson.annotation.JsonInclude;
import jakarta.annotation.Nullable;
import org.janus.shared.domain.client.Actor;

import java.util.UUID;

/**
 * Who made the event happen. How they proved who they are stays in the audit log.
 *
 * @param actingAs the user in whose place an operator did it. The others do not have the field
 */
record Author(Actor.Type type, @Nullable UUID id, @Nullable @JsonInclude(JsonInclude.Include.NON_NULL) UUID actingAs) {

    static final Author JANUS = new Author(Actor.Type.SYSTEM, null, null);

    static Author of(Actor actor) {
        return new Author(actor.type(), actor.id(), actor.actingAs());
    }
}
