package org.janus.shared.domain.deadletter;

/**
 * Where the queues of all modules leave what they give up.
 */
public interface DeadLetters {

    /**
     * Joins the transaction that is open, so that the letter leaves its queue only when it is safe here.
     */
    void keep(DeadLetter letter);
}
