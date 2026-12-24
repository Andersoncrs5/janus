package org.janus.modules.authorization.domain.access;

/**
 * Slugs of the roles that the application itself relies on.
 */
public final class SystemRoles {

    public static final String MASTER = "master";
    public static final String ADMIN = "admin";
    public static final String USER = "user";

    private SystemRoles() {
    }
}
