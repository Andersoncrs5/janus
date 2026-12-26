package org.janus.shared.infrastructure.web;

import jakarta.annotation.Nullable;

import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Writes lines of comma separated values, as RFC 4180 describes them.
 */
public final class Csv {

    /**
     * How a formula starts. Spreadsheets also run the ones that come in a file, whoever wrote them.
     */
    private static final String FORMULA_STARTS = "=+-@\t\r";

    private Csv() {
    }

    public static String line(Object... values) {
        return Stream.of(values).map(Csv::escape).collect(Collectors.joining(",", "", "\r\n"));
    }

    private static String escape(@Nullable Object value) {
        String text = value == null ? "" : value.toString();
        if (value instanceof String && !text.isEmpty() && FORMULA_STARTS.indexOf(text.charAt(0)) >= 0) {
            text = "'" + text;
        }
        return text.matches("(?s).*[\",\r\n].*") ? '"' + text.replace("\"", "\"\"") + '"' : text;
    }
}
