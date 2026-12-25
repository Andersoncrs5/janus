package org.janus.modules.oauth.adapter.in.web;

import io.smallrye.common.annotation.RunOnVirtualThread;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.DELETE;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import lombok.RequiredArgsConstructor;
import org.janus.modules.oauth.application.dto.connection.ConnectedApplicationDTO;
import org.janus.modules.oauth.port.in.connection.IAdministerConnectedApplicationsUseCase;
import org.janus.modules.oauth.port.in.connection.IManageConnectedApplicationsUseCase;
import org.janus.shared.domain.result.Result;
import org.janus.shared.infrastructure.security.access.CurrentUser;
import org.janus.shared.infrastructure.security.access.RequiresPermission;
import org.janus.shared.infrastructure.security.access.RequiresSession;
import org.janus.shared.infrastructure.web.Answer;
import org.janus.shared.infrastructure.web.Idempotent;
import org.janus.shared.infrastructure.web.Responses;
import org.jboss.resteasy.reactive.RestResponse;

import java.util.List;
import java.util.UUID;

@Path("/v1/connected-application")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
@RequiredArgsConstructor
public class ConnectedApplicationController {

    private final IManageConnectedApplicationsUseCase applications;
    private final IAdministerConnectedApplicationsUseCase administration;
    private final CurrentUser currentUser;

    @GET
    @RunOnVirtualThread
    @RequiresSession
    public RestResponse<Answer<List<ConnectedApplicationDTO>>> find() {
        return Responses.of(Result.ok(applications.find(currentUser.id())), "Applications found!");
    }

    @DELETE
    @Path("/{id}")
    @Idempotent
    @RunOnVirtualThread
    @RequiresSession
    public RestResponse<Answer<Void>> remove(@PathParam("id") UUID id) {
        return Responses.of(applications.remove(currentUser.id(), id), "Application removed!");
    }

    @GET
    @Path("/user/{userId}")
    @RunOnVirtualThread
    @RequiresPermission("connected-applications:read")
    public RestResponse<Answer<List<ConnectedApplicationDTO>>> findOf(@PathParam("userId") UUID userId) {
        return Responses.of(administration.find(userId), "Applications found!");
    }

    @DELETE
    @Path("/user/{userId}/{id}")
    @Idempotent
    @RunOnVirtualThread
    @RequiresPermission("connected-applications:revoke")
    public RestResponse<Answer<Void>> revoke(@PathParam("userId") UUID userId, @PathParam("id") UUID id) {
        return Responses.of(
                administration.remove(userId, id, currentUser.caller()), "Application of the user removed!");
    }
}
