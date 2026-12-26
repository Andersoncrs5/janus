package org.janus.shared.domain.event;

import jakarta.annotation.Nullable;

/**
 * Something that somebody wanted and did not get. Unlike a {@link DomainEvent} it changes nothing, so it only matters
 * to who looks for abuse. Whoever refuses fires it as a CDI event.
 */
public interface Refusal {

    /**
     * What was refused, such as {@code login.refused}. It never changes.
     */
    String type();

    /**
     * The id of what it is about, {@code null} when nobody knows.
     */
    @Nullable
    String subject();

    /**
     * Code of the answer, such as {@code invalid_credentials}, {@code null} when it had none.
     */
    @Nullable
    String reason();
}
