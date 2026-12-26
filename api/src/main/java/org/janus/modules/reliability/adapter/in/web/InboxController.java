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
import org.janus.modules.reliability.application.dto.inbox.InboxFilterDTO;
import org.janus.modules.reliability.application.dto.inbox.InboxMessageDTO;
import org.janus.modules.reliability.port.in.command.IFindInboxMessagesUseCase;
import org.janus.shared.domain.page.Page;
import org.janus.shared.domain.result.Result;
import org.janus.shared.infrastructure.security.access.RequiresPermission;
import org.janus.shared.infrastructure.web.Answer;
import org.janus.shared.infrastructure.web.Responses;
import org.jboss.resteasy.reactive.RestResponse;

import java.util.UUID;

@Tag(name = "Inbox")
@Path("/v1/inbox")
@Produces(MediaType.APPLICATION_JSON)
@RequiredArgsConstructor
public class InboxController {

    private final IFindInboxMessagesUseCase findMessages;

    @GET
    @RunOnVirtualThread
    @RequiresPermission("inbox:read")
    @Operation(summary = "Search the commands that came")
    @APIResponse(responseCode = "200", description = "A page of them, the newest first")
    public RestResponse<Page<InboxMessageDTO>> findAll(@Valid @BeanParam InboxFilterDTO filter) {
        return Responses.page(Result.ok(findMessages.findAll(filter)), InboxMessageDTO::of);
    }

    @GET
    @Path("/{id}")
    @RunOnVirtualThread
    @RequiresPermission("inbox:read")
    @Operation(summary = "Find a command that came")
    @APIResponse(responseCode = "200", description = "The command, and how it ended")
    @APIResponse(responseCode = "404", description = "There is no such command")
    public RestResponse<Answer<InboxMessageDTO>> findById(@PathParam("id") UUID id) {
        return Responses.of(findMessages.findById(id), InboxMessageDTO::of, "Inbox message found!");
    }
}
