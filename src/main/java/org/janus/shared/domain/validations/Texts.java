package org.janus.shared.domain.validations;

import java.util.regex.Pattern;

/**
 * What people can read. Control characters end a line in a log or in the head of an e-mail, the database has no place
 * for the zero, and some signs turn around the text that comes after them.
 */
public final class Texts {

    private static final String READABLE =
            "[^\\p{Cc}\\p{Cs}\\u2028\\u2029\\u202A-\\u202E\\u2066-\\u2069\\uFEFF]";
    static final String SINGLE_LINE = READABLE + "*+";
    static final String MANY_LINES = "(?:[\\r\\n\\t]|" + READABLE + ")*+";

    private static final Pattern LINE = Pattern.compile(SINGLE_LINE);

    private Texts() {
    }

    public static boolean isSingleLine(String text) {
        return LINE.matcher(text).matches();
    }
}
