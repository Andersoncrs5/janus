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
    MANY_FAILURES,
    /** Another program has what tells a device of the user apart from others. */
    COPIED_DEVICE,
    /** The user threw this device out. */
    REVOKED_DEVICE;

    private static final Set<LoginOddity> ALARMS = Set.of(MANY_FAILURES, COPIED_DEVICE, REVOKED_DEVICE);

    /**
     * @return whether it looks like somebody else. One new thing alone happens to everybody who travels, or who has
     * another computer
     */
    public static boolean isSuspicious(Set<LoginOddity> oddities) {
        return oddities.stream().anyMatch(ALARMS::contains) || oddities.containsAll(Set.of(NEW_PLACE, NEW_PROGRAM));
    }
}
