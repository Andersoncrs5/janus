package org.janus.shared.domain.deadletter;

import org.janus.shared.domain.result.Result;

/**
 * A queue that takes back what it gave up.
 */
public interface DeadLetterQueue {

    String name();

    /**
     * Puts the letter in the queue again, in the transaction that is open.
     *
     * @return a failure when it would be of no use
     */
    Result<Void> resend(DeadLetter letter);

    /**
     * Whether nobody may see what is in the letters.
     */
    default boolean hasSecrets() {
        return false;
    }
}
