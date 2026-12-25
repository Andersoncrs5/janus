package org.janus.modules.job.port.out;

import org.janus.modules.job.application.dto.JobHistoryFilterDTO;
import org.janus.modules.job.application.dto.JobRunFilterDTO;
import org.janus.modules.job.domain.JobRun;
import org.janus.shared.domain.page.Page;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

public interface JobRunRepository {

    /**
     * @return whether the job did not run yet
     */
    boolean start(JobRun run);

    /**
     * Does nothing when the run was given up meanwhile.
     */
    void finish(JobRun run);

    /**
     * Notes that these still run.
     */
    void see(Set<UUID> runs, OffsetDateTime now);

    /**
     * Gives up the ones that nobody saw since the given time.
     *
     * @return them
     */
    List<JobRun> lose(OffsetDateTime notSeenSince, OffsetDateTime now, String reason);

    Optional<JobRun> findById(UUID id);

    /**
     * @return the last run of each of these jobs, if there is one
     */
    List<JobRun> findLast(Set<String> jobs);

    /**
     * @return the last ones first
     */
    Page<JobRun> findAll(String job, JobRunFilterDTO filter);

    /**
     * @return the last ones of all jobs first
     */
    Page<JobRun> findAll(JobHistoryFilterDTO filter);
}
