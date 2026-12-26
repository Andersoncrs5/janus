package org.janus.shared.domain.job;

/**
 * Something that Janus does from time to time, in one instance only. The settings say when, and operators may change
 * it.
 */
public interface Job {

    /**
     * Never changes, because the history knows the job by it.
     */
    String name();

    /**
     * What it does, for operators.
     */
    String description();

    /**
     * Runs again some minutes after it failed, also when it failed in the middle. An exception means that it failed, too.
     */
    JobReport run();
}
