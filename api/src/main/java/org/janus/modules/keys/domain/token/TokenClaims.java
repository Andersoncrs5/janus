package org.janus.modules.keys.domain.token;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Collection;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * What the tokens say with the names of the standards.
 */
public final class TokenClaims {

    /**
     * Whose token it is: a user, or an application that acts for itself.
     */
    public static final String SUBJECT = "sub";

    public static final String AUDIENCE = "aud";

    /**
     * The application that got the token (RFC 9068). The tokens of the sessions of Janus have none.
     */
    public static final String CLIENT_ID = "client_id";

    /**
     * What the application may do with the token, separated by spaces.
     */
    public static final String SCOPE = "scope";

    /**
     * The session of the user in Janus.
     */
    public static final String SESSION_ID = "sid";

    /**
     * Who really has the token, when it is not the user that it is about (RFC 8693).
     */
    public static final String ACTOR = "act";

    /**
     * The slugs of the roles of the user.
     */
    public static final String ROLES = "roles";

    /**
     * In seconds since 1970.
     */
    public static final String EXPIRES_AT = "exp";

    private TokenClaims() {
    }

    /**
     * @return who a token is for
     */
    public static Set<String> audiencesOf(Map<String, Object> claims) {
        return claims.get(AUDIENCE) instanceof Collection<?> several
                ? several.stream().map(String::valueOf).collect(Collectors.toSet())
                : Set.of((String) claims.get(AUDIENCE));
    }

    public static OffsetDateTime expirationOf(Map<String, Object> claims) {
        long seconds = ((Number) claims.get(EXPIRES_AT)).longValue();
        return Instant.ofEpochSecond(seconds).atOffset(ZoneOffset.UTC);
    }

    /**
     * @return what a token is for
     */
    public static Set<String> scopesOf(Map<String, Object> claims) {
        String scope = (String) claims.get(SCOPE);
        return scope == null ? Set.of() : Set.of(scope.split(" "));
    }
}
