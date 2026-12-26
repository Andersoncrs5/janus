package org.janus.shared.infrastructure.persistence.queue;

/**
 * A repository whose rows wait for somebody to take care of them. Operators see how many there are.
 */
public interface HasQueue {

    Queue queue();
}
