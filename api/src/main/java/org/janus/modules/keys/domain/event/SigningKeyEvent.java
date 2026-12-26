package org.janus.modules.keys.domain.event;

import org.janus.shared.domain.event.DomainEvent;

/**
 * Something that happened to the keys that sign the tokens.
 */
public interface SigningKeyEvent extends DomainEvent {

    String kid();

    @Override
    default String subject() {
        return kid();
    }
}
