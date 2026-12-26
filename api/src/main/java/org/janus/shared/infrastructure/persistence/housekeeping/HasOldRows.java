package org.janus.shared.infrastructure.persistence.housekeeping;

/**
 * A repository whose rows do not have to stay forever. The daily housekeeping deletes the old ones.
 */
public interface HasOldRows {

    OldRows oldRows();
}
