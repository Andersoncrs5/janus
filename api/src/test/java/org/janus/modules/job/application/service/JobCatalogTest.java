package org.janus.modules.job.application.service;

import org.janus.shared.domain.job.Job;
import org.janus.shared.domain.job.JobReport;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.janus.modules.job.JobSamples.job;

@Tag("unit")
@DisplayName("JobCatalog")
class JobCatalogTest {

    private static final Job CLEAN = job("clean", () -> JobReport.done("Clean"));

    @Test
    @DisplayName("knows the jobs of all modules by their names")
    void finds() {
        JobCatalog catalog = new JobCatalog(List.of(CLEAN));

        assertThat(catalog.find("clean")).contains(CLEAN);
        assertThat(catalog.find("cook")).isEmpty();
        assertThat(catalog.names()).containsExactly("clean");
    }

    @Test
    @DisplayName("does not start with two jobs of the same name, because they would share a history")
    void sameName() {
        assertThatThrownBy(() -> new JobCatalog(List.of(CLEAN, CLEAN))).isInstanceOf(IllegalStateException.class);
    }
}
