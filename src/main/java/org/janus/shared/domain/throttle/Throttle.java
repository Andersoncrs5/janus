package org.janus.shared.domain.throttle;

import org.janus.shared.domain.result.Result;

import java.time.Duration;
import java.util.Optional;

/**
 * Slows down somebody who tries the same thing too often, such as guessing a password.
 */
public interface Throttle {

    /**
     * Counts an attempt before it is made, so that many at the same time do not get through together.
     *
     * @param action  what is tried
     * @param subject who tries it, or on whom
     * @return how long to wait after too many attempts; the attempt must not be made then, and does not count
     */
    Optional<Duration> attempt(String action, String subject, ThrottlePolicy policy);

    /**
     * Takes back an attempt that turned out to be a good one.
     */
    void refund(String action, String subject);

    /**
     * Forgets every attempt.
     */
    void clear(String action, String subject);

    /**
     * What to answer to an attempt that must not be made yet.
     */
    static <T> Result<T> refusal(Duration wait) {
        return Result.<T>tooManyRequests("Too many failed attempts. Try again later", wait)
                .withCode("too_many_attempts");
    }
}
