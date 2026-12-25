package org.janus.modules.authentication.domain.session;

import java.util.Set;

/**
 * Something about a login that is not as it always was with this account.
 */
public enum LoginOddity {

    /** The user never came from this part of the network. */
    NEW_PLACE,

    /** The user never had this browser on this system. */
    NEW_PROGRAM,

    /** Somebody gave wrong passwords or codes right before. */
    MANY_FAILURES;

    /**
     * @return whether it looks like somebody else. One new thing alone happens to everybody who travels, or who has
     * another computer
     */
    public static boolean isSuspicious(Set<LoginOddity> oddities) {
        return oddities.contains(MANY_FAILURES) || oddities.containsAll(Set.of(NEW_PLACE, NEW_PROGRAM));
    }
}
