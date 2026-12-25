package org.janus.shared.infrastructure.security.access;

import jakarta.annotation.Nullable;

/**
 * Reads the header {@code Authorization} (RFC 6750).
 */
public final class BearerToken {

    private static final String SCHEME = "Bearer ";

    private BearerToken() {
    }

    /**
     * @return the access token in the header, if there is one
     */
    @Nullable
    public static String in(@Nullable String authorization) {
        return authorization != null && authorization.regionMatches(true, 0, SCHEME, 0, SCHEME.length())
                ? authorization.substring(SCHEME.length()).strip()
                : null;
    }
}
