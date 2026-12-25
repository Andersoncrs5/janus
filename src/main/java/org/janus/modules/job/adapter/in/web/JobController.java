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
import org.janus.modules.job.application.dto.JobDTO;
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

@Path("/v1/job")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
@RequiredArgsConstructor
public class JobController {

    private final IManageJobsUseCase jobs;

    @GET
    @RunOnVirtualThread
    @RequiresPermission("jobs:read")
    public RestResponse<Answer<List<JobDTO>>> findAll() {
        return Responses.of(Result.ok(jobs.findAll().stream().map(JobDTO::of).toList()), "Jobs found!");
    }

    @GET
    @Path("/{name}")
    @RunOnVirtualThread
    @RequiresPermission("jobs:read")
    public RestResponse<Answer<JobDTO>> findByName(@PathParam("name") String name) {
        return Responses.of(jobs.findByName(name), JobDTO::of, "Job found!");
    }

    @GET
    @Path("/{name}/run")
    @RunOnVirtualThread
    @RequiresPermission("jobs:read")
    public RestResponse<Page<JobRunDTO>> findRuns(
            @PathParam("name") String name, @Valid @BeanParam JobRunFilterDTO filter) {
        return Responses.page(jobs.findRuns(name, filter), JobRunDTO::of);
    }

    @GET
    @Path("/{name}/run/{id}")
    @RunOnVirtualThread
    @RequiresPermission("jobs:read")
    public RestResponse<Answer<JobRunDTO>> findRun(@PathParam("name") String name, @PathParam("id") UUID id) {
        return Responses.of(jobs.findRun(name, id), JobRunDTO::of, "Run found!");
    }

    @POST
    @Path("/{name}/run")
    @Idempotent
    @RunOnVirtualThread
    @RequiresPermission("jobs:run")
    public RestResponse<Answer<JobRunDTO>> run(@PathParam("name") String name) {
        return Responses.of(jobs.run(name), JobRunDTO::of, "Job started!");
    }

    @PUT
    @Path("/{name}/schedule")
    @Idempotent
    @RunOnVirtualThread
    @RequiresPermission("jobs:update")
    public RestResponse<Answer<JobDTO>> reschedule(
            @PathParam("name") String name, @NotNull @Valid ScheduleDTO schedule) {
        return Responses.of(jobs.reschedule(name, schedule.cron()), JobDTO::of, "Schedule changed!");
    }

    @DELETE
    @Path("/{name}/schedule")
    @Idempotent
    @RunOnVirtualThread
    @RequiresPermission("jobs:update")
    public RestResponse<Answer<JobDTO>> resetSchedule(@PathParam("name") String name) {
        return Responses.of(jobs.resetSchedule(name), JobDTO::of, "The settings say when the job runs!");
    }

    @POST
    @Path("/{name}/pause")
    @Idempotent
    @RunOnVirtualThread
    @RequiresPermission("jobs:update")
    public RestResponse<Answer<JobDTO>> pause(@PathParam("name") String name) {
        return Responses.of(jobs.pause(name), JobDTO::of, "Job paused!");
    }

    @POST
    @Path("/{name}/resume")
    @Idempotent
    @RunOnVirtualThread
    @RequiresPermission("jobs:update")
    public RestResponse<Answer<JobDTO>> resume(@PathParam("name") String name) {
        return Responses.of(jobs.resume(name), JobDTO::of, "The job runs by itself again!");
    }
}
