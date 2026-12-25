package org.janus.modules.scim.domain.filter;

import jakarta.annotation.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The words, the signs and the values of a filter, one after the other.
 */
final class Tokens {

    /**
     * A sign, a text between quotes, or a word. The dots, the colons and the numbers belong to the word.
     */
    private static final Pattern TOKEN = Pattern.compile(
            "\\s*(?:(?<sign>[()\\[\\]])|(?<text>\"[^\"\\\\]*+(?:\\\\.[^\"\\\\]*+)*+\")|(?<word>[\\w$.:+-]++))\\s*");
    private static final Pattern ESCAPE = Pattern.compile("\\\\(u[0-9a-fA-F]{4}|.)");

    private final List<String> all;
    private int next;

    private Tokens(List<String> all) {
        this.all = all;
    }

    static Tokens of(String text) {
        List<String> tokens = new ArrayList<>();
        Matcher matcher = TOKEN.matcher(text);
        int end = 0;
        while (matcher.lookingAt()) {
            tokens.add(matcher.group().strip());
            end = matcher.end();
            matcher.region(end, text.length());
        }
        if (end < text.length()) {
            throw new NotAFilterException("Nobody understands what is at the character " + (end + 1));
        }
        return new Tokens(tokens);
    }

    boolean hasNext() {
        return next < all.size();
    }

    /**
     * @return whether the sign was there
     */
    boolean skip(String sign) {
        boolean found = hasNext() && all.get(next).equals(sign);
        next += found ? 1 : 0;
        return found;
    }

    boolean skipWord(String word) {
        boolean found = hasNext() && all.get(next).equalsIgnoreCase(word);
        next += found ? 1 : 0;
        return found;
    }

    void skipAll() {
        next = all.size();
    }

    void expect(String sign) {
        if (!skip(sign)) {
            fail("'" + sign + "'");
        }
    }

    String word(String what) {
        if (!hasNext() || !isWord(all.get(next))) {
            return fail(what);
        }
        return all.get(next++);
    }

    private static boolean isWord(String token) {
        char first = token.charAt(0);
        return Character.isLetter(first) || first == '$' || first == '.' || first == '_';
    }

    /**
     * No resource has a number in it, so a number is not a value.
     *
     * @return a text, a boolean, or {@code null} when that is the value
     */
    @Nullable
    Object value() {
        if (!hasNext()) {
            return fail("a value");
        }
        String token = all.get(next++);
        if (token.startsWith("\"")) {
            return textOf(token.substring(1, token.length() - 1));
        }
        return switch (token) {
            case "true", "false" -> Boolean.valueOf(token);
            case "null" -> null;
            default -> failAt(next - 1, "a value");
        };
    }

    private static String textOf(String written) {
        return ESCAPE.matcher(written).replaceAll(escape -> Matcher.quoteReplacement(switch (escape.group(1).charAt(0)) {
            case 'b' -> "\b";
            case 'f' -> "\f";
            case 'n' -> "\n";
            case 'r' -> "\r";
            case 't' -> "\t";
            case 'u' -> escape.group(1).length() == 1
                    ? "u"
                    : String.valueOf((char) Integer.parseInt(escape.group(1).substring(1), 16));
            default -> escape.group(1);
        }));
    }

    /**
     * @return the result, when nothing comes after it
     */
    <T> T last(T result) {
        return hasNext() ? fail("the end, 'and' or 'or'") : result;
    }

    <T> T fail(String expected) {
        return failAt(next, expected);
    }

    private <T> T failAt(int place, String expected) {
        throw new NotAFilterException("There should be " + expected
                + (place < all.size() ? " where '" + all.get(place) + "' is" : " at the end"));
    }
}
