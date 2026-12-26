package org.janus.shared.domain.page;

import org.janus.shared.domain.enums.EnumValue;

import java.util.Locale;

/**
 * A column that a list can be sorted by. Its value is how the API calls it, such as {@code fullName}. Enums implement it,
 * so that only the columns that they name get into the SQL.
 */
public interface SortColumn extends EnumValue {

    /**
     * Every enum has it.
     */
    String name();

    /**
     * How the table calls it.
     */
    default String getColumn() {
        return name().toLowerCase(Locale.ROOT);
    }

    /**
     * Nobody has to say how to sort: the newest comes first, and names go from A to Z.
     */
    default boolean isDescending() {
        return name().endsWith("_AT");
    }
}
