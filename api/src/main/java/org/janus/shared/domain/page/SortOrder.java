package org.janus.shared.domain.page;

import org.jspecify.annotations.Nullable;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import static java.util.stream.Collectors.joining;

/**
 * How a list is sorted by one of its columns.
 */
public record SortOrder(SortColumn column, boolean descending) {

    private static final String ASCENDING = "asc";
    private static final String DESCENDING = "desc";

    public static SortOrder by(SortColumn column) {
        return new SortOrder(column, column.isDescending());
    }

    /**
     * Reads what somebody wants, such as {@code name,createdAt:asc}. What comes first counts more.
     *
     * @param texts     each may have several columns, with commas between them
     * @param byDefault how to sort when nobody says it. Its enum has all the columns
     * @throws IllegalArgumentException with a message for whoever wrote it
     */
    public static List<SortOrder> parse(@Nullable List<String> texts, SortColumn byDefault) {
        List<SortColumn> known = List.of(byDefault.getClass().getEnumConstants());
        Map<SortColumn, SortOrder> orders = new LinkedHashMap<>();
        for (String text : texts == null ? List.<String>of() : texts) {
            for (String part : text.split(",")) {
                if (!part.isBlank()) {
                    SortOrder order = parseOne(part.strip(), known);
                    if (orders.put(order.column(), order) != null) {
                        throw new IllegalArgumentException("'" + order.column().getValue() + "' is there twice");
                    }
                }
            }
        }
        return orders.isEmpty() ? List.of(by(byDefault)) : List.copyOf(orders.values());
    }

    private static SortOrder parseOne(String text, List<SortColumn> known) {
        String[] parts = text.split(":", 2);
        SortColumn column = known.stream()
                .filter(candidate -> candidate.getValue().equalsIgnoreCase(parts[0].strip()))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("'" + parts[0] + "' is not one of "
                        + known.stream().map(SortColumn::getValue).collect(joining(", "))));
        return parts.length == 1 ? by(column) : new SortOrder(column, isDescending(parts[1].strip()));
    }

    private static boolean isDescending(String direction) {
        return switch (direction.toLowerCase(Locale.ROOT)) {
            case ASCENDING -> false;
            case DESCENDING -> true;
            default -> throw new IllegalArgumentException("'" + direction + "' is neither asc nor desc");
        };
    }

    /**
     * What is not known comes last, whatever the direction.
     */
    public String toSql() {
        return column.getColumn() + (descending ? " DESC NULLS LAST" : " ASC");
    }
}
