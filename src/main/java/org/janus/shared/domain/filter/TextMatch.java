package org.janus.shared.domain.filter;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;

/**
 * Where the text of a filter has to be in what it looks at.
 */
@Getter
@RequiredArgsConstructor
public enum TextMatch {

    EXACT(1, "", ""),
    STARTS_WITH(1, "", "%"),
    ENDS_WITH(3, "%", ""),
    CONTAINS(3, "%", "%");

    /**
     * A shorter text finds almost everything, and makes the database read the whole table for it.
     */
    private final int minLength;

    private final String before;
    private final String after;

    public boolean accepts(@Nullable String text) {
        return text == null || text.isBlank() || text.strip().length() >= minLength;
    }

    /**
     * @return what LIKE needs, with a backslash before the signs of the text that mean something to it
     */
    public String patternOf(String text) {
        return before + text.strip().replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + after;
    }
}
