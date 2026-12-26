package org.janus.modules.reliability.adapter.in.web;

import io.smallrye.common.annotation.RunOnVirtualThread;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import jakarta.ws.rs.BeanParam;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.DELETE;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.MediaType;
import lombok.RequiredArgsConstructor;
import org.eclipse.microprofile.openapi.annotations.Operation;
import org.eclipse.microprofile.openapi.annotations.responses.APIResponse;
import org.eclipse.microprofile.openapi.annotations.tags.Tag;
import org.janus.modules.reliability.application.dto.deadletter.DeadLetterDTO;
import org.janus.modules.reliability.application.dto.deadletter.DeadLetterFilterDTO;
import org.janus.modules.reliability.application.dto.deadletter.ResentLettersDTO;
import org.janus.modules.reliability.port.in.deadletter.IManageDeadLettersUseCase;
import org.janus.modules.reliability.port.in.deadletter.IResendDeadLettersUseCase;
import org.janus.shared.domain.page.Page;
import org.janus.shared.domain.result.Result;
import org.janus.shared.infrastructure.security.access.CurrentUser;
import org.janus.shared.infrastructure.security.access.RequiresPermission;
import org.janus.shared.infrastructure.web.Answer;
import org.janus.shared.infrastructure.web.Idempotent;
import org.janus.shared.infrastructure.web.Responses;
import org.jboss.resteasy.reactive.RestResponse;

import java.util.UUID;

@Tag(name = "Dead letters")
@Path("/v1/dead-letter")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
@RequiredArgsConstructor
public class DeadLetterController {

    private final IManageDeadLettersUseCase deadLetters;
    private final IResendDeadLettersUseCase resendDeadLetters;
    private final CurrentUser currentUser;

    @GET
    @RunOnVirtualThread
    @RequiresPermission("dead-letters:read")
    @Operation(summary = "Search the dead letters")
    @APIResponse(responseCode = "200", description = "A page of them, the newest first")
    public RestResponse<Page<DeadLetterDTO>> findAll(@Valid @BeanParam DeadLetterFilterDTO filter) {
        return Responses.page(Result.ok(deadLetters.findAll(filter)), DeadLetterDTO::withoutPayload);
    }

    @GET
    @Path("/{id}")
    @RunOnVirtualThread
    @RequiresPermission("dead-letters:read")
    @Operation(summary = "Find a dead letter")
    @APIResponse(responseCode = "200", description = "The dead letter, with the whole message")
    @APIResponse(responseCode = "404", description = "There is no such dead letter")
    public RestResponse<Answer<DeadLetterDTO>> findById(@PathParam("id") UUID id) {
        return Responses.of(deadLetters.findById(id), "Dead letter found!");
    }

    @POST
    @Path("/resend")
    @Idempotent
    @RunOnVirtualThread
    @RequiresPermission("dead-letters:resend")
    @Operation(summary = "Send many dead letters again")
    @APIResponse(responseCode = "200", description = "How many went back to their queue")
    public RestResponse<Answer<ResentLettersDTO>> resendAll(@NotBlank @Size(max = 100) @QueryParam("queue") String queue) {
        return Responses.of(
                Result.ok(resendDeadLetters.execute(queue, currentUser.caller())), "Dead letters sent again!");
    }

    @POST
    @Path("/{id}/resend")
    @Idempotent
    @RunOnVirtualThread
    @RequiresPermission("dead-letters:resend")
    @Operation(summary = "Send a dead letter again")
    @APIResponse(responseCode = "200", description = "It went back to its queue")
    @APIResponse(responseCode = "404", description = "There is no such dead letter")
    @APIResponse(responseCode = "409", description =
            "Its queue does not take it, because the events of its kind are turned off")
    public RestResponse<Answer<Void>> resend(@PathParam("id") UUID id) {
        return Responses.of(deadLetters.resend(id, currentUser.caller()), "Dead letter sent again!");
    }

    @DELETE
    @Path("/{id}")
    @Idempotent
    @RunOnVirtualThread
    @RequiresPermission("dead-letters:discard")
    @Operation(summary = "Throw a dead letter away")
    @APIResponse(responseCode = "200", description = "It is not here anymore")
    @APIResponse(responseCode = "404", description = "There is no such dead letter")
    public RestResponse<Answer<Void>> discard(@PathParam("id") UUID id) {
        return Responses.of(deadLetters.discard(id), "Dead letter thrown away!");
    }
}
