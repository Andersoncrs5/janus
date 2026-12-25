package org.janus.modules.reliability.application.service.outbox;

import jakarta.annotation.Nullable;
import org.janus.shared.domain.client.Actor;

import java.util.UUID;

/**
 * Who made the event happen. How they proved who they are stays in the audit log.
 */
record Author(Actor.Type type, @Nullable UUID id) {

    static final Author JANUS = new Author(Actor.Type.SYSTEM, null);

    static Author of(Actor actor) {
        return new Author(actor.type(), actor.id());
    }
}
