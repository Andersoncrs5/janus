package org.janus.shared.domain.event;

import java.util.Locale;

/**
 * What may happen to a record. It is the last part of the name of the event that tells about it.
 */
public enum Change {

    CREATED,
    UPDATED,
    DELETED;

    public String of(String record) {
        return record + "." + name().toLowerCase(Locale.ROOT);
    }
}
