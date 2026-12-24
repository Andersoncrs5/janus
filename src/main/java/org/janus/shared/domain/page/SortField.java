package org.janus.shared.domain.page;

/**
 * A field a list can be sorted by. Implemented by enums, so only known columns reach the SQL text.
 */
public interface SortField {

    String getColumn();

    String getDirection();
}
