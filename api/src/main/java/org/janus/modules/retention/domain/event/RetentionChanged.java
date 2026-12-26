package org.janus.modules.retention.domain.event;

import org.janus.shared.domain.event.FieldChange;
import org.janus.shared.domain.event.InternalEvent;

import java.util.List;

/**
 * An operator changed how long a history stays, or gave the choice back to the settings.
 */
public record RetentionChanged(String history, List<FieldChange> changes) implements InternalEvent {

    @Override
    public String type() {
        return "retention.updated";
    }

    @Override
    public String subject() {
        return history;
    }
}
