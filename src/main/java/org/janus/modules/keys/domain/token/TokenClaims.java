package org.janus.modules.keys.domain.token;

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
     * The slugs of the roles of the user.
     */
    public static final String ROLES = "roles";

    private TokenClaims() {
    }
}
