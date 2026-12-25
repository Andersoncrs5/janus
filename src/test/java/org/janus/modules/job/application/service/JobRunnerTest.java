package org.janus.modules.job.application.service;

import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import io.opentelemetry.api.trace.Tracer;
import io.opentelemetry.api.trace.TracerProvider;
import io.opentelemetry.sdk.trace.SdkTracerProvider;
import io.opentelemetry.sdk.trace.data.SpanData;
import org.janus.modules.job.JobSamples;
import org.janus.modules.job.domain.JobRun;
import org.janus.modules.job.domain.RunStatus;
import org.janus.modules.job.port.out.JobRunRepository;
import org.janus.shared.domain.job.JobReport;
import org.janus.shared.infrastructure.observability.RequestTrace;
import org.janus.support.CapturedLog;
import org.janus.support.RecordedSpans;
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

import java.time.Duration;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Supplier;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.janus.modules.job.JobSamples.job;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("JobRunner")
class JobRunnerTest {

    @Mock
    JobRunRepository runs;

    @Mock
    JobArchive archive;

    @Captor
    ArgumentCaptor<JobRun> finished;

    @Captor
    ArgumentCaptor<Boolean> mayRecover;

    TestClock clock = new TestClock();
    MeterRegistry meters = new SimpleMeterRegistry();
    JobRunner runner;
    AtomicReference<String> traceOfTheWork = new AtomicReference<>();

    private void run(Supplier<JobReport> work) {
        RecordedSpans spans = new RecordedSpans();
        Tracer tracer = SdkTracerProvider.builder().addSpanProcessor(spans).build().get("test");
        runner = new JobRunner(new JobCatalog(List.of(job("clean", () -> {
            traceOfTheWork.set(RequestTrace.current());
            clock.advance(Duration.ofSeconds(3));
            return work.get();
        }))), runs, archive, tracer, meters, clock);
        runner.run(JobSamples.run("clean", clock.now()));
        verify(archive).finish(finished.capture(), mayRecover.capture());
        assertThat(spans.find(span -> true)).returns("job clean", SpanData::getName);
    }

    private double count(String outcome) {
        return meters.get("janus.job.runs").tag("name", "clean").tag("outcome", outcome).timer().count();
    }

    @Test
    @DisplayName("writes down what the job did, and where its trace is")
    void succeeds() {
        run(() -> JobReport.done("12 rows deleted"));

        assertThat(finished.getValue())
                .returns(RunStatus.SUCCEEDED, JobRun::status)
                .returns("12 rows deleted", JobRun::report)
                .returns(clock.now(), JobRun::finishedAt);
        assertThat(finished.getValue().startedAt()).isEqualTo(clock.now().minusSeconds(3));
        assertThat(finished.getValue().traceparent()).isNotNull().isEqualTo(traceOfTheWork.get());
        assertThat(count("succeeded")).isEqualTo(1);
        assertThat(count("failed")).as("begins with zero, so that Prometheus sees the first one").isZero();
    }

    static Stream<Arguments> failures() {
        return Stream.of(
                argumentSet("the job found something that somebody has to look at",
                        (Supplier<JobReport>) () -> JobReport.needsSomebody("Somebody changed the audit log"),
                        "Somebody changed the audit log", false),
                argumentSet("the job could not do all of it",
                        (Supplier<JobReport>) () -> JobReport.failed("2 users forgotten, but not 1 other"),
                        "2 users forgotten, but not 1 other", true),
                argumentSet("the job broke", (Supplier<JobReport>) () -> {
                    throw new IllegalStateException("no such table");
                }, "IllegalStateException: no such table", true));
    }

    @ParameterizedTest
    @MethodSource("failures")
    @DisplayName("writes down why it failed: ")
    void fails(Supplier<JobReport> work, String why, boolean again) {
        try (CapturedLog log = new CapturedLog(JobRunner.class)) {
            run(work);

            assertThat(log.lines()).singleElement().asString().startsWith("ERROR The job clean failed: " + why);
        }
        assertThat(finished.getValue()).returns(RunStatus.FAILED, JobRun::status).returns(why, JobRun::report);
        assertThat(mayRecover.getValue()).isEqualTo(again);
        assertThat(count("failed")).isEqualTo(1);
    }

    @Test
    @DisplayName("counts a failure apart when the job runs again soon, because nobody has to do anything yet")
    void runsAgain() {
        when(archive.finish(any(), anyBoolean())).thenReturn(true);

        run(() -> JobReport.failed("The database is away"));

        assertThat(count("postponed")).isEqualTo(1);
        assertThat(count("failed")).isZero();
    }

    @Test
    @DisplayName("shows the other instances that the job still runs here")
    void alive() {
        runner = new JobRunner(new JobCatalog(List.of()), runs, archive, null, meters, clock);
        runner.showSignOfLife();
        verifyNoInteractions(runs);

        JobRun run = JobSamples.run("clean", clock.now());
        runner = new JobRunner(new JobCatalog(List.of(job("clean", () -> {
            clock.advance(Duration.ofSeconds(5));
            runner.showSignOfLife();
            return JobReport.done("Clean");
        }))), runs, archive, TracerProvider.noop().get("test"), meters, clock);
        runner.run(run);
        runner.showSignOfLife();

        verify(runs, times(1)).see(Set.of(run.id()), clock.now());
    }
}
