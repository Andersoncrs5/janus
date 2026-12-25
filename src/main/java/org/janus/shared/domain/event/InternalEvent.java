package org.janus.shared.domain.event;

/**
 * Something that only concerns Janus itself, such as what operators do with its queues. It goes to the audit log and
 * the metrics, and other systems do not hear about it.
 */
public interface InternalEvent extends DomainEvent {
}
