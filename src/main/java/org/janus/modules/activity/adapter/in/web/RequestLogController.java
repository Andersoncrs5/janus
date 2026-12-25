package org.janus.modules.activity.adapter.in.web;

import io.smallrye.common.annotation.RunOnVirtualThread;
import jakarta.validation.Valid;
import jakarta.ws.rs.BeanParam;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import lombok.RequiredArgsConstructor;
import org.eclipse.microprofile.openapi.annotations.Operation;
import org.eclipse.microprofile.openapi.annotations.responses.APIResponse;
import org.eclipse.microprofile.openapi.annotations.tags.Tag;
import org.janus.modules.activity.application.dto.request.RequestFilterDTO;
import org.janus.modules.activity.application.dto.request.RequestRecordDTO;
import org.janus.modules.activity.port.in.request.IFindRequestsUseCase;
import org.janus.shared.domain.page.Slice;
import org.janus.shared.infrastructure.security.access.RequiresPermission;
import org.jboss.resteasy.reactive.RestResponse;

@Tag(name = "Request log")
@Path("/v1/request-log")
@Produces(MediaType.APPLICATION_JSON)
@RequiredArgsConstructor
public class RequestLogController {

    private final IFindRequestsUseCase findRequests;

    @GET
    @RunOnVirtualThread
    @RequiresPermission("request-log:read")
    @Operation(summary = "Search the requests")
    @APIResponse(responseCode = "200", description = "The requests, the newest first")
    public RestResponse<Slice<RequestRecordDTO>> find(@Valid @BeanParam RequestFilterDTO filter) {
        return RestResponse.ok(findRequests.execute(filter.toFilter(), filter.getBefore(), filter.getSize())
                .map(RequestRecordDTO::of));
    }
}
