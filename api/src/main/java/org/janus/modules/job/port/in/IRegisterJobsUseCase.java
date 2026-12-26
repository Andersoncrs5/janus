package org.janus.modules.job.port.in;

public interface IRegisterJobsUseCase {

    /**
     * Writes down the jobs that this version of Janus has, and when the settings want them to run.
     *
     * @throws IllegalStateException when a schedule in the settings is wrong
     */
    void execute();
}
