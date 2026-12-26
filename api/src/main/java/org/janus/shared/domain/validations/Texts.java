package org.janus.shared.domain.validations;

import jakarta.annotation.Nullable;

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
    private static final Pattern UNREADABLE = Pattern.compile("(?s)(?!" + READABLE + ").");
    private static final Pattern PERSON_OF_AN_ADDRESS = Pattern.compile("[^\\s<>()\\[\\]:;,\"@]{1,64}+@");
    private static final int LONGEST_IN_LOG = 500;

    private Texts() {
    }

    public static boolean isSingleLine(String text) {
        return LINE.matcher(text).matches();
    }

    /**
     * For the answers of other systems, which may have anything in them: a line that looks like one of Janus, or whose
     * e-mail it is about.
     */
    public static String forLog(@Nullable String said) {
        if (said == null) {
            return "nothing";
        }
        String text = said.length() > LONGEST_IN_LOG ? said.substring(0, LONGEST_IN_LOG) + "…" : said;
        return PERSON_OF_AN_ADDRESS.matcher(UNREADABLE.matcher(text).replaceAll(" ")).replaceAll("…@");
    }
}
