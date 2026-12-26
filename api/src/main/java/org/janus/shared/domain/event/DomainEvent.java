package org.janus.shared.domain.event;

/**
 * Something that happened, which other modules and other systems may want to know. Whoever makes it happen fires it as a
 * CDI event in the same transaction. It has ids only: who needs more, and may see it, asks for it.
 */
public interface DomainEvent {

    /**
     * The name that other systems rely on, such as {@code user.created}. It never changes.
     */
    String type();

    /**
     * The id of what it is about.
     */
    String subject();
}
