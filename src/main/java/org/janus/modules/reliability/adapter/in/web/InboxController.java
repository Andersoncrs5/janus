package org.janus.modules.reliability.adapter.in.web;

import io.smallrye.common.annotation.RunOnVirtualThread;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.ws.rs.BeanParam;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.DELETE;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.PATCH;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import lombok.RequiredArgsConstructor;
import org.janus.modules.reliability.application.dto.inbox.InboxFilterDTO;
import org.janus.modules.reliability.application.dto.inbox.UpdateInboxDTO;
import org.janus.modules.reliability.domain.entity.InboxEntity;
import org.janus.modules.reliability.port.in.inbox.IDeleteInboxByIdUseCase;
import org.janus.modules.reliability.port.in.inbox.IExistsInboxByMessageKeyAndConsumerGroupUseCase;
import org.janus.modules.reliability.port.in.inbox.IExistsInboxByMessageKeyUseCase;
import org.janus.modules.reliability.port.in.inbox.IFindAllInboxUseCase;
import org.janus.modules.reliability.port.in.inbox.IFindInboxByIdUseCase;
import org.janus.modules.reliability.port.in.inbox.IFindInboxByMessageKeyAndConsumerGroupUseCase;
import org.janus.modules.reliability.port.in.inbox.IUpdateInboxUseCase;
import org.janus.shared.domain.page.Page;
import org.janus.shared.domain.result.Result;
import org.janus.shared.infrastructure.idempotency.Idempotent;
import org.janus.shared.infrastructure.security.access.RequiresPermission;
import org.janus.shared.infrastructure.web.Responses;

import java.util.UUID;

@Path("/v1/inbox")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
@RequiredArgsConstructor
public class InboxController {

    private final IFindAllInboxUseCase findAllInbox;
    private final IDeleteInboxByIdUseCase deleteInboxById;
    private final IExistsInboxByMessageKeyAndConsumerGroupUseCase existsInboxByMessageKeyAndConsumerGroup;
    private final IExistsInboxByMessageKeyUseCase existsInboxByMessageKey;
    private final IFindInboxByIdUseCase findInboxById;
    private final IFindInboxByMessageKeyAndConsumerGroupUseCase findInboxByMessageKeyAndConsumerGroup;
    private final IUpdateInboxUseCase updateInbox;

    @GET
    @Idempotent
    @RunOnVirtualThread
    @RequiresPermission("reliability:inbox:read")
    public Response findAll(
            @Valid @BeanParam InboxFilterDTO dto
    ) {
        Page<InboxEntity> result = findAllInbox.execute(dto);

        return Response.status(Response.Status.OK)
                .entity(result)
                .build();
    }

    @GET
    @Path("/{id}")
    @Idempotent
    @RunOnVirtualThread
    @RequiresPermission("reliability:inbox:read")
    public Response findById(@PathParam("id") UUID id) {
        Result<InboxEntity> result = findInboxById.execute(id);

        return Responses.of(result, "OK!");
    }

    @DELETE
    @Path("/{id}")
    @Idempotent
    @RunOnVirtualThread
    @RequiresPermission("reliability:inbox:purge")
    public Response delete(@PathParam("id") UUID id) {
        Result<Void> result = deleteInboxById.execute(id);

        return Responses.of(result, "Inbox record deleted!");
    }

    @GET
    @Path("/exists/message-key")
    @Idempotent
    @RunOnVirtualThread
    @RequiresPermission("reliability:inbox:read")
    public Response existsByMessageKey(@QueryParam("messageKey") String messageKey) {
        Result<Boolean> result =
                existsInboxByMessageKey.execute(messageKey);

        return Responses.of(result, "OK!");
    }

    @GET
    @Path("/exists/message-key-consumer-group")
    @Idempotent
    @RunOnVirtualThread
    @RequiresPermission("reliability:inbox:read")
    public Response existsByMessageKeyAndConsumerGroup(
            @QueryParam("messageKey") String messageKey,
            @QueryParam("consumerGroup") String consumerGroup) {
        boolean exists = existsInboxByMessageKeyAndConsumerGroup.execute(messageKey, consumerGroup);

        return Responses.of(Result.ok(exists), "OK!");
    }

    @GET
    @Path("/by-message-key-and-consumer-group")
    @Idempotent
    @RunOnVirtualThread
    @RequiresPermission("reliability:inbox:read")
    public Response findByMessageKeyAndConsumerGroup(
            @QueryParam("messageKey") String messageKey,
            @QueryParam("consumerGroup") String consumerGroup) {
        Result<InboxEntity> result = findInboxByMessageKeyAndConsumerGroup.execute(messageKey, consumerGroup)
                .map(Result::ok)
                .orElseGet(() -> Result.notFound("Inbox record not found"));

        return Responses.of(result, "OK!");
    }

    @PATCH
    @Path("/{id}")
    @Idempotent
    @RunOnVirtualThread
    @RequiresPermission("reliability:inbox:update")
    public Response update(
            @PathParam("id") UUID id,
            @NotNull @Valid UpdateInboxDTO dto) {
        Result<InboxEntity> result = updateInbox.execute(id, dto);

        return Responses.of(result, "Inbox record updated!");
    }
}
