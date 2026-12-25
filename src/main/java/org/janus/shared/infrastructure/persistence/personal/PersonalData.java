package org.janus.shared.infrastructure.persistence.personal;

import jakarta.annotation.Nullable;
import lombok.With;

import java.util.List;

/**
 * What a table has about a user. In all the SQL here {@code me} is the id of the user.
 *
 * @param table   where it is
 * @param name    what a copy calls it
 * @param whose   the condition of the rows that are about the user
 * @param copied  the columns that the user gets in a copy, or expressions with a name. The first one orders the rows.
 *                None when the user could do nothing with it, such as the digest of a password
 * @param change  what takes the person out of the rows when Janus forgets the user, {@code null} when they go or stay
 * @param staying why the rows stay as they are, {@code null} when they do not
 */
@With
public record PersonalData(
        String table,
        String name,
        String whose,
        List<String> copied,
        @Nullable String change,
        @Nullable String staying
) {

    /**
     * Rows that go away with the user.
     */
    public static PersonalData deleted(String table) {
        return new PersonalData(table, camelCase(table), "user_id = me", List.of(), null, null);
    }

    /**
     * Rows that stay without the person in them.
     *
     * @param change for the SET of an UPDATE
     */
    public static PersonalData changed(String table, String change) {
        return deleted(table).withChange(change);
    }

    /**
     * Rows that Janus may keep, and for how long.
     */
    public static PersonalData kept(String table, String why) {
        return deleted(table).withStaying(why);
    }

    public PersonalData copying(String... columns) {
        return withCopied(List.of(columns));
    }

    public boolean stays() {
        return staying != null;
    }

    private static String camelCase(String table) {
        StringBuilder name = new StringBuilder();
        for (String word : table.split("_")) {
            name.append(name.isEmpty() ? word : Character.toUpperCase(word.charAt(0)) + word.substring(1));
        }
        return name.toString();
    }

    /**
     * @return the columns with the names that they have in the copy
     */
    public List<String> namedColumns() {
        return copied.stream().map(column -> {
            int as = column.lastIndexOf(" AS ");
            String expression = as < 0 ? column : column.substring(0, as);
            String name = as < 0 ? column : column.substring(as + 4);
            return expression + " AS \"" + camelCase(name) + "\"";
        }).toList();
    }
}
