package org.janus.modules.reliability.adapter.in.web;

import io.smallrye.common.annotation.RunOnVirtualThread;
import jakarta.validation.Valid;
import jakarta.ws.rs.BeanParam;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import lombok.RequiredArgsConstructor;
import org.eclipse.microprofile.openapi.annotations.Operation;
import org.eclipse.microprofile.openapi.annotations.responses.APIResponse;
import org.eclipse.microprofile.openapi.annotations.tags.Tag;
import org.janus.modules.reliability.application.dto.outbox.OutboxEventDTO;
import org.janus.modules.reliability.application.dto.outbox.OutboxFilterDTO;
import org.janus.modules.reliability.port.in.outbox.IFindOutboxEventsUseCase;
import org.janus.shared.domain.page.Page;
import org.janus.shared.domain.result.Result;
import org.janus.shared.infrastructure.security.access.RequiresPermission;
import org.janus.shared.infrastructure.web.Answer;
import org.janus.shared.infrastructure.web.Responses;
import org.jboss.resteasy.reactive.RestResponse;

import java.util.UUID;
import java.util.function.Function;

@Tag(name = "Outbox")
@Path("/v1/outbox")
@Produces(MediaType.APPLICATION_JSON)
@RequiredArgsConstructor
public class OutboxController {

    private final IFindOutboxEventsUseCase findEvents;

    @GET
    @RunOnVirtualThread
    @RequiresPermission("outbox:read")
    @Operation(summary = "List the events for other systems", description = """
            The ones that wait for Kafka, the ones that it took, and the ones that it refused, which are also at
            `/v1/dead-letter`. They stay for as long as `/v1/retention/outbox` says.""")
    @APIResponse(responseCode = "200", description = "A page of events, the newest first")
    public RestResponse<Page<OutboxEventDTO>> findAll(@Valid @BeanParam OutboxFilterDTO filter) {
        return Responses.page(Result.ok(findEvents.findAll(filter)), Function.identity());
    }

    @GET
    @Path("/{id}")
    @RunOnVirtualThread
    @RequiresPermission("outbox:read")
    @Operation(summary = "Find an event for other systems")
    @APIResponse(responseCode = "200", description = "The event, and what it says")
    @APIResponse(responseCode = "404", description = "There is no such event")
    public RestResponse<Answer<OutboxEventDTO>> findById(@PathParam("id") UUID id) {
        return Responses.of(findEvents.findById(id), "Event found!");
    }
}
