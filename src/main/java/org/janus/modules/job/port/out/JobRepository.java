package org.janus.modules.job.port.out;

import org.janus.modules.job.domain.JobState;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;

public interface JobRepository {

    Optional<JobState> find(String name);

    /**
     * Nobody else changes it until the transaction ends.
     */
    Optional<JobState> findForUpdate(String name);

    /**
     * @return the ones with these names, in alphabetical order
     */
    List<JobState> findAll(Set<String> names);

    void save(JobState job);

    /**
     * Finds the job that is due for longer and does not run now. Nobody else gets it until the transaction ends.
     */
    Optional<JobState> findDueForUpdate(Set<String> names, OffsetDateTime now);
}
