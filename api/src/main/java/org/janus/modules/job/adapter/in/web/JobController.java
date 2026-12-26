package org.janus.modules.job.adapter.in.web;

import io.smallrye.common.annotation.RunOnVirtualThread;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.ws.rs.BeanParam;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.DELETE;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.PUT;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import lombok.RequiredArgsConstructor;
import org.eclipse.microprofile.openapi.annotations.Operation;
import org.eclipse.microprofile.openapi.annotations.responses.APIResponse;
import org.eclipse.microprofile.openapi.annotations.tags.Tag;
import org.janus.modules.job.application.dto.JobDTO;
import org.janus.modules.job.application.dto.JobHistoryFilterDTO;
import org.janus.modules.job.application.dto.JobRunDTO;
import org.janus.modules.job.application.dto.JobRunFilterDTO;
import org.janus.modules.job.application.dto.ScheduleDTO;
import org.janus.modules.job.port.in.IManageJobsUseCase;
import org.janus.shared.domain.page.Page;
import org.janus.shared.domain.result.Result;
import org.janus.shared.infrastructure.security.access.RequiresPermission;
import org.janus.shared.infrastructure.web.Answer;
import org.janus.shared.infrastructure.web.Idempotent;
import org.janus.shared.infrastructure.web.Responses;
import org.jboss.resteasy.reactive.RestResponse;

import java.util.List;
import java.util.UUID;

@Tag(name = "Jobs")
@Path("/v1/job")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
@RequiredArgsConstructor
public class JobController {

    private final IManageJobsUseCase jobs;

    @GET
    @RunOnVirtualThread
    @RequiresPermission("jobs:read")
    @Operation(summary = "List the jobs")
    @APIResponse(responseCode = "200", description = "The jobs, each one with its last run")
    public RestResponse<Answer<List<JobDTO>>> findAll() {
        return Responses.of(Result.ok(jobs.findAll().stream().map(JobDTO::of).toList()), "Jobs found!");
    }

    @GET
    @Path("/run")
    @RunOnVirtualThread
    @RequiresPermission("jobs:read")
    @Operation(summary = "List the runs of all jobs",
            description = "They stay for as long as `/v1/retention/job-runs` says.")
    @APIResponse(responseCode = "200", description = "A page of runs, the newest first")
    public RestResponse<Page<JobRunDTO>> findHistory(@Valid @BeanParam JobHistoryFilterDTO filter) {
        return Responses.page(Result.ok(jobs.findHistory(filter)), JobRunDTO::of);
    }

    @GET
    @Path("/{name}")
    @RunOnVirtualThread
    @RequiresPermission("jobs:read")
    @Operation(summary = "Find a job")
    @APIResponse(responseCode = "200", description = "The job with its last run")
    @APIResponse(responseCode = "404", description = "There is no such job")
    public RestResponse<Answer<JobDTO>> findByName(@PathParam("name") String name) {
        return Responses.of(jobs.findByName(name), JobDTO::of, "Job found!");
    }

    @GET
    @Path("/{name}/run")
    @RunOnVirtualThread
    @RequiresPermission("jobs:read")
    @Operation(summary = "List the runs of a job")
    @APIResponse(responseCode = "200", description = "A page of runs, the newest first")
    @APIResponse(responseCode = "404", description = "There is no such job")
    public RestResponse<Page<JobRunDTO>> findRuns(
            @PathParam("name") String name, @Valid @BeanParam JobRunFilterDTO filter) {
        return Responses.page(jobs.findRuns(name, filter), JobRunDTO::of);
    }

    @GET
    @Path("/{name}/run/{id}")
    @RunOnVirtualThread
    @RequiresPermission("jobs:read")
    @Operation(summary = "Find a run")
    @APIResponse(responseCode = "200", description = "The run")
    @APIResponse(responseCode = "404", description = "There is no such job or run")
    public RestResponse<Answer<JobRunDTO>> findRun(@PathParam("name") String name, @PathParam("id") UUID id) {
        return Responses.of(jobs.findRun(name, id), JobRunDTO::of, "Run found!");
    }

    @POST
    @Path("/{name}/run")
    @Idempotent
    @RunOnVirtualThread
    @RequiresPermission("jobs:run")
    @Operation(summary = "Start a job now", description = "Does not wait for it to finish: find the run to know.")
    @APIResponse(responseCode = "202", description = "The run that started")
    @APIResponse(responseCode = "404", description = "There is no such job")
    @APIResponse(responseCode = "409", description = "The job is running")
    public RestResponse<Answer<JobRunDTO>> run(@PathParam("name") String name) {
        return Responses.of(jobs.run(name), JobRunDTO::of, "Job started!");
    }

    @PUT
    @Path("/{name}/schedule")
    @Idempotent
    @RunOnVirtualThread
    @RequiresPermission("jobs:update")
    @Operation(summary = "Choose when a job runs")
    @APIResponse(responseCode = "200", description = "The job with its new schedule")
    @APIResponse(responseCode = "400", description = "The schedule is not a cron expression")
    @APIResponse(responseCode = "404", description = "There is no such job")
    public RestResponse<Answer<JobDTO>> reschedule(
            @PathParam("name") String name, @NotNull @Valid ScheduleDTO schedule) {
        return Responses.of(jobs.reschedule(name, schedule.cron()), JobDTO::of, "Schedule changed!");
    }

    @DELETE
    @Path("/{name}/schedule")
    @Idempotent
    @RunOnVirtualThread
    @RequiresPermission("jobs:update")
    @Operation(summary = "Let the settings say when a job runs again")
    @APIResponse(responseCode = "200", description = "The job with the schedule of the settings")
    @APIResponse(responseCode = "404", description = "There is no such job")
    public RestResponse<Answer<JobDTO>> resetSchedule(@PathParam("name") String name) {
        return Responses.of(jobs.resetSchedule(name), JobDTO::of, "The settings say when the job runs!");
    }

    @POST
    @Path("/{name}/pause")
    @Idempotent
    @RunOnVirtualThread
    @RequiresPermission("jobs:update")
    @Operation(summary = "Keep a job from running by itself")
    @APIResponse(responseCode = "200", description = "The job, which only operators start now")
    @APIResponse(responseCode = "404", description = "There is no such job")
    public RestResponse<Answer<JobDTO>> pause(@PathParam("name") String name) {
        return Responses.of(jobs.pause(name), JobDTO::of, "Job paused!");
    }

    @POST
    @Path("/{name}/resume")
    @Idempotent
    @RunOnVirtualThread
    @RequiresPermission("jobs:update")
    @Operation(summary = "Let a job run by itself again")
    @APIResponse(responseCode = "200", description = "The job with the time of its next run")
    @APIResponse(responseCode = "404", description = "There is no such job")
    public RestResponse<Answer<JobDTO>> resume(@PathParam("name") String name) {
        return Responses.of(jobs.resume(name), JobDTO::of, "The job runs by itself again!");
    }
}
