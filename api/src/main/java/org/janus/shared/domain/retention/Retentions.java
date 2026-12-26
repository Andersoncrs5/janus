package org.janus.shared.domain.retention;

/**
 * How long each history stays right now, as the operators or the settings say.
 */
public interface Retentions {

    Retention of(History history);
}
