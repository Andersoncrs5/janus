package org.janus.modules.activity.adapter.in.web;

import io.smallrye.common.annotation.RunOnVirtualThread;
import jakarta.validation.Valid;
import jakarta.ws.rs.BeanParam;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import lombok.RequiredArgsConstructor;
import org.janus.modules.activity.application.dto.request.RequestFilterDTO;
import org.janus.modules.activity.application.dto.request.RequestRecordDTO;
import org.janus.modules.activity.port.in.request.IFindRequestsUseCase;
import org.janus.shared.infrastructure.security.access.RequiresPermission;

@Path("/v1/request-log")
@Produces(MediaType.APPLICATION_JSON)
@RequiredArgsConstructor
public class RequestLogController {

    private final IFindRequestsUseCase findRequests;

    @GET
    @RunOnVirtualThread
    @RequiresPermission("request-log:read")
    public Response find(@Valid @BeanParam RequestFilterDTO filter) {
        return Response.ok(findRequests.execute(filter.toFilter(), filter.getBefore(), filter.getSize())
                .map(RequestRecordDTO::of)).build();
    }
}
