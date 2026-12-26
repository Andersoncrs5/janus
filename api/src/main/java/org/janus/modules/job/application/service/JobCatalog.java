package org.janus.modules.job.application.service;

import io.quarkus.arc.All;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import org.janus.shared.domain.job.Job;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * The jobs of all modules.
 */
@ApplicationScoped
public class JobCatalog {

    private final Map<String, Job> jobs;

    @Inject
    public JobCatalog(@All List<Job> jobs) {
        this.jobs = jobs.stream().collect(Collectors.toUnmodifiableMap(Job::name, Function.identity()));
    }

    public Optional<Job> find(String name) {
        return Optional.ofNullable(jobs.get(name));
    }

    public Set<String> names() {
        return jobs.keySet();
    }

    public Collection<Job> all() {
        return jobs.values();
    }
}
