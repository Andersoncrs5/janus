package org.janus.modules.retention.adapter.in.web;

import io.smallrye.common.annotation.RunOnVirtualThread;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.DELETE;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.PUT;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import lombok.RequiredArgsConstructor;
import org.eclipse.microprofile.openapi.annotations.Operation;
import org.eclipse.microprofile.openapi.annotations.responses.APIResponse;
import org.eclipse.microprofile.openapi.annotations.tags.Tag;
import org.janus.modules.retention.application.dto.ChangeRetentionDTO;
import org.janus.modules.retention.application.dto.RetentionDTO;
import org.janus.modules.retention.port.in.IManageRetentionUseCase;
import org.janus.shared.domain.result.Result;
import org.janus.shared.infrastructure.security.access.RequiresPermission;
import org.janus.shared.infrastructure.web.Answer;
import org.janus.shared.infrastructure.web.Idempotent;
import org.janus.shared.infrastructure.web.Responses;
import org.jboss.resteasy.reactive.RestResponse;

import java.util.List;

@Tag(name = "Retention")
@Path("/v1/retention")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
@RequiredArgsConstructor
public class RetentionController {

    private final IManageRetentionUseCase retention;

    @GET
    @RunOnVirtualThread
    @RequiresPermission("retention:read")
    @Operation(summary = "List how long each history stays")
    @APIResponse(responseCode = "200", description = "The histories, such as the audit log and the runs of the jobs")
    public RestResponse<Answer<List<RetentionDTO>>> findAll() {
        return Responses.of(Result.ok(retention.findAll()), "Histories found!");
    }

    @GET
    @Path("/{history}")
    @RunOnVirtualThread
    @RequiresPermission("retention:read")
    @Operation(summary = "Find how long a history stays")
    @APIResponse(responseCode = "200", description = "Whether it goes away, and after how many days")
    @APIResponse(responseCode = "404", description = "There is no such history")
    public RestResponse<Answer<RetentionDTO>> findByName(@PathParam("history") String history) {
        return Responses.of(retention.findByName(history), "History found!");
    }

    @PUT
    @Path("/{history}")
    @Idempotent
    @RunOnVirtualThread
    @RequiresPermission("retention:update")
    @Operation(summary = "Choose how long a history stays", description = """
            Counts for all instances from the next night on, when the job `delete-old-rows` or `forget-audit-records`
            runs. What it deletes is gone for good. A log stays for `minimumDays` at least, whatever comes.""")
    @APIResponse(responseCode = "200", description = "How long it stays from now on")
    @APIResponse(responseCode = "400", description = "Shorter than `minimumDays`")
    @APIResponse(responseCode = "404", description = "There is no such history")
    @APIResponse(responseCode = "409", description = "Somebody else changed it at the same time")
    public RestResponse<Answer<RetentionDTO>> change(
            @PathParam("history") String history, @NotNull @Valid ChangeRetentionDTO change) {
        return Responses.of(retention.change(history, change), "Retention changed!");
    }

    @DELETE
    @Path("/{history}")
    @Idempotent
    @RunOnVirtualThread
    @RequiresPermission("retention:update")
    @Operation(summary = "Let the settings say how long a history stays again")
    @APIResponse(responseCode = "200", description = "How long it stays by the settings")
    @APIResponse(responseCode = "404", description = "There is no such history")
    public RestResponse<Answer<RetentionDTO>> reset(@PathParam("history") String history) {
        return Responses.of(retention.reset(history), "The settings say how long it stays!");
    }
}
