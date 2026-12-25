package org.janus.modules.job.port.in;

public interface IRunDueJobsUseCase {

    /**
     * Starts the jobs whose time has come, unless another instance does it, and does not wait for them.
     */
    void execute();
}
