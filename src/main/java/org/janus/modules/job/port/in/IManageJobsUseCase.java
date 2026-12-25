package org.janus.modules.job.port.in;

import org.janus.modules.job.application.dto.JobHistoryFilterDTO;
import org.janus.modules.job.application.dto.JobRunFilterDTO;
import org.janus.modules.job.domain.JobOverview;
import org.janus.modules.job.domain.JobRun;
import org.janus.modules.job.domain.JobState;
import org.janus.shared.domain.page.Page;
import org.janus.shared.domain.result.Result;

import java.util.List;
import java.util.UUID;

public interface IManageJobsUseCase {

    List<JobOverview> findAll();

    Result<JobOverview> findByName(String name);

    /**
     * @return the last ones of all jobs first
     */
    Page<JobRun> findHistory(JobHistoryFilterDTO filter);

    /**
     * @return the last ones first
     */
    Result<Page<JobRun>> findRuns(String name, JobRunFilterDTO filter);

    Result<JobRun> findRun(String name, UUID id);

    /**
     * Starts the job now, whether it is paused or not, and does not wait for it.
     */
    Result<JobRun> run(String name);

    /**
     * The settings do not count for the job anymore.
     */
    Result<JobState> reschedule(String name, String cron);

    /**
     * The settings say again when the job runs.
     */
    Result<JobState> resetSchedule(String name);

    /**
     * The job does not run by itself until somebody goes on with it.
     */
    Result<JobState> pause(String name);

    Result<JobState> resume(String name);
}
