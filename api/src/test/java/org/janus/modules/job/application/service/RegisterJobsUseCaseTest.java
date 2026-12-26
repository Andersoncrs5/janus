package org.janus.modules.job.application.service;

import org.janus.modules.job.domain.JobState;
import org.janus.modules.job.port.out.JobRepository;
import org.janus.shared.domain.job.JobReport;
import org.janus.shared.infrastructure.properties.CronJobProperties;
import org.janus.support.ConfigMappings;
import org.janus.support.TestClock;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.janus.modules.job.JobSamples.job;
import static org.janus.modules.job.JobSamples.state;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("RegisterJobsUseCase")
class RegisterJobsUseCaseTest {

    private static final String NIGHT = "0 20 3 * * ?";

    @Mock
    JobRepository repository;

    @Captor
    ArgumentCaptor<JobState> saved;

    TestClock clock = new TestClock();

    private void register(Map<String, String> schedules) {
        Map<String, String> settings = schedules.entrySet().stream()
                .collect(Collectors.toMap(entry -> "janus.cron-jobs.schedules." + entry.getKey(), Map.Entry::getValue));
        CronJobProperties properties = ConfigMappings.of(CronJobProperties.class, settings);
        new RegisterJobsUseCase(new JobCatalog(List.of(job("clean", () -> JobReport.done("Clean")))), repository,
                properties, clock).execute();
    }

    private JobState saved() {
        verify(repository).save(saved.capture());
        return saved.getValue();
    }

    @Test
    @DisplayName("writes a new job down, with the time of its first run")
    void newJob() {
        when(repository.findForUpdate("clean")).thenReturn(Optional.empty());

        register(Map.of("clean", NIGHT));

        assertThat(saved())
                .returns("clean", JobState::name)
                .returns("Does clean", JobState::description)
                .returns(NIGHT, JobState::cron)
                .returns(true, JobState::isEnabled)
                .returns(false, JobState::isCustomized)
                .returns(OffsetDateTime.parse("2030-01-01T03:20:00Z"), JobState::nextRunAt);
    }

    @Test
    @DisplayName("lets a job without a schedule wait for an operator")
    void noSchedule() {
        when(repository.findForUpdate("clean")).thenReturn(Optional.empty());

        register(Map.of());

        assertThat(saved()).returns(null, JobState::cron).returns(null, JobState::nextRunAt);
    }

    @Test
    @DisplayName("follows the settings when they change")
    void newSettings() {
        when(repository.findForUpdate("clean")).thenReturn(Optional.of(state("clean", clock.now().plusHours(1))));

        register(Map.of("clean", "0 0 5 * * ?"));

        assertThat(saved())
                .returns("0 0 5 * * ?", JobState::cron)
                .returns(OffsetDateTime.parse("2030-01-01T05:00:00Z"), JobState::nextRunAt);
    }

    static Stream<Arguments> untouched() {
        return Stream.of(
                argumentSet("the time of the next run, also when it was missed",
                        state("clean", new TestClock().now().minusDays(1)), NIGHT),
                argumentSet("the schedule that an operator chose",
                        state("clean", new TestClock().now().plusDays(1)).toBuilder()
                                .cron("0 0 7 * * ?").isCustomized(true).build(), NIGHT),
                argumentSet("a paused job",
                        state("clean", null).toBuilder().isEnabled(false).build(), NIGHT));
    }

    @ParameterizedTest
    @MethodSource("untouched")
    @DisplayName("does not touch")
    void keeps(JobState state, String configured) {
        when(repository.findForUpdate("clean")).thenReturn(Optional.of(state));

        register(Map.of("clean", configured));

        verify(repository, never()).save(any());
    }

    @Test
    @DisplayName("tells which setting is wrong")
    void wrongSetting() {
        when(repository.findForUpdate("clean")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> register(Map.of("clean", "tonight"))).isInstanceOf(IllegalStateException.class)
                .hasMessageStartingWith("janus.cron-jobs.schedules.clean must be a cron expression");
    }
}
