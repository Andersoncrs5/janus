package org.janus.modules.scim.domain.resource;

import jakarta.annotation.Nullable;

import java.util.Arrays;

/**
 * Says which version of a resource somebody has, so that they do not undo what somebody else did (RFC 7644, 3.14).
 */
public final class EntityTag {

    private static final String ANY = "*";

    private EntityTag() {
    }

    public static String of(long version) {
        return "W/\"" + version + "\"";
    }

    /**
     * @param header one or more tags, as in {@code If-Match}. Without it, every version is fine
     */
    public static boolean matches(@Nullable String header, long version) {
        return header == null || Arrays.stream(header.split(","))
                .map(String::strip)
                .anyMatch(tag -> tag.equals(ANY) || strong(tag).equals(strong(of(version))));
    }

    private static String strong(String tag) {
        return tag.startsWith("W/") ? tag.substring(2) : tag;
    }
}
