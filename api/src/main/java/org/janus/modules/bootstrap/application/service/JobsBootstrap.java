package org.janus.modules.bootstrap.application.service;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.job.port.in.IRegisterJobsUseCase;

@ApplicationScoped
@RequiredArgsConstructor
public class JobsBootstrap implements BootstrapStep {

    private final IRegisterJobsUseCase registerJobs;

    @Override
    public void execute() {
        registerJobs.execute();
    }
}
