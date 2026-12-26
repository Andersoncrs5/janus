package org.janus.shared.domain.deadletter;

import org.janus.shared.domain.result.Result;
import org.janus.shared.domain.security.Caller;

/**
 * A queue that takes back what it gave up.
 */
public interface DeadLetterQueue {

    String name();

    /**
     * Puts the letter in the queue again, in the transaction that is open.
     *
     * @param operator who wants it
     * @return a failure when it would be of no use
     */
    Result<Void> resend(DeadLetter letter, Caller operator);

    /**
     * Whether nobody may see what is in the letters.
     */
    default boolean hasSecrets() {
        return false;
    }
}
