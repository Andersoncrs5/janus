package org.janus.modules.oauth.adapter.in.web;

import io.smallrye.common.annotation.RunOnVirtualThread;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.DELETE;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import lombok.RequiredArgsConstructor;
import org.janus.modules.oauth.port.in.connection.IAdministerConnectedApplicationsUseCase;
import org.janus.modules.oauth.port.in.connection.IManageConnectedApplicationsUseCase;
import org.janus.shared.domain.result.Result;
import org.janus.shared.infrastructure.security.access.CurrentUser;
import org.janus.shared.infrastructure.security.access.RequiresPermission;
import org.janus.shared.infrastructure.security.access.RequiresSession;
import org.janus.shared.infrastructure.web.Idempotent;
import org.janus.shared.infrastructure.web.Responses;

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
    public Response find() {
        return Responses.of(Result.ok(applications.find(currentUser.id())), "Applications found!");
    }

    @DELETE
    @Path("/{id}")
    @Idempotent
    @RunOnVirtualThread
    @RequiresSession
    public Response remove(@PathParam("id") UUID id) {
        return Responses.of(applications.remove(currentUser.id(), id), "Application removed!");
    }

    @GET
    @Path("/user/{userId}")
    @RunOnVirtualThread
    @RequiresPermission("connected-applications:read")
    public Response findOf(@PathParam("userId") UUID userId) {
        return Responses.of(administration.find(userId), "Applications found!");
    }

    @DELETE
    @Path("/user/{userId}/{id}")
    @Idempotent
    @RunOnVirtualThread
    @RequiresPermission("connected-applications:revoke")
    public Response revoke(@PathParam("userId") UUID userId, @PathParam("id") UUID id) {
        return Responses.of(
                administration.remove(userId, id, currentUser.caller()), "Application of the user removed!");
    }
}
