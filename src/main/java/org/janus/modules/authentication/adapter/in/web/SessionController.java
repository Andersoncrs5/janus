package org.janus.modules.authentication.adapter.in.web;

import io.smallrye.common.annotation.RunOnVirtualThread;
import jakarta.validation.Valid;
import jakarta.ws.rs.BeanParam;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.DELETE;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import lombok.RequiredArgsConstructor;
import org.eclipse.microprofile.openapi.annotations.Operation;
import org.eclipse.microprofile.openapi.annotations.responses.APIResponse;
import org.eclipse.microprofile.openapi.annotations.tags.Tag;
import org.janus.modules.authentication.application.dto.session.SessionDTO;
import org.janus.modules.authentication.application.dto.session.SessionFilterDTO;
import org.janus.modules.authentication.application.dto.session.UserSessionDTO;
import org.janus.modules.authentication.port.in.session.IAdministerSessionsUseCase;
import org.janus.modules.authentication.port.in.session.IManageSessionsUseCase;
import org.janus.shared.domain.page.Page;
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

@Tag(name = "Sessions")
@Path("/v1/session")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
@RequiredArgsConstructor
public class SessionController {

    private final IManageSessionsUseCase sessions;
    private final IAdministerSessionsUseCase administration;
    private final CurrentUser currentUser;

    @GET
    @RunOnVirtualThread
    @RequiresPermission("sessions:read")
    @Operation(summary = "Search the sessions of everybody")
    @APIResponse(responseCode = "200", description = "A page of sessions")
    public RestResponse<Page<SessionDTO>> findAll(@Valid @BeanParam SessionFilterDTO filter) {
        return Responses.page(Result.ok(administration.find(filter)), SessionDTO::of);
    }

    @GET
    @Path("/{id}")
    @RunOnVirtualThread
    @RequiresPermission("sessions:read")
    @Operation(summary = "Find a session")
    @APIResponse(responseCode = "200", description = "The session, also when it is over")
    @APIResponse(responseCode = "404", description = "There is no such session")
    public RestResponse<Answer<SessionDTO>> findById(@PathParam("id") UUID id) {
        return Responses.of(administration.findById(id).map(SessionDTO::of), "Session found!");
    }

    @DELETE
    @Path("/{id}")
    @Idempotent
    @RunOnVirtualThread
    @RequiresPermission("sessions:revoke")
    @Operation(summary = "End the session of anybody")
    @APIResponse(responseCode = "200", description = "The session ended")
    @APIResponse(responseCode = "403", description = "The user can do more than you")
    @APIResponse(responseCode = "404", description = "There is no such session")
    public RestResponse<Answer<Void>> end(@PathParam("id") UUID id) {
        return Responses.of(administration.end(id, currentUser.caller()), "Session ended!");
    }

    @DELETE
    @Path("/user/{userId}")
    @Idempotent
    @RunOnVirtualThread
    @RequiresPermission("sessions:revoke")
    @Operation(summary = "End all the sessions of a user")
    @APIResponse(responseCode = "200", description = "How many sessions ended")
    @APIResponse(responseCode = "403", description = "The user can do more than you")
    public RestResponse<Answer<Integer>> endAll(@PathParam("userId") UUID userId) {
        return Responses.of(administration.endAll(userId, currentUser.caller()), "All sessions of the user ended!");
    }

    @GET
    @Path("/me")
    @RunOnVirtualThread
    @RequiresSession
    @Operation(summary = "List where you are logged in")
    @APIResponse(responseCode = "200", description = "Your sessions")
    public RestResponse<Answer<List<UserSessionDTO>>> findMine() {
        UUID current = currentUser.caller().credentialId();
        List<UserSessionDTO> mine = sessions.findActive(currentUser.id()).stream()
                .map(session -> UserSessionDTO.of(session, current))
                .toList();

        return Responses.of(Result.ok(mine), "Sessions found!");
    }

    @DELETE
    @Path("/me")
    @Idempotent
    @RunOnVirtualThread
    @RequiresSession(personal = true)
    @Operation(summary = "End all your sessions but this one")
    @APIResponse(responseCode = "200", description = "How many sessions ended")
    public RestResponse<Answer<Integer>> endOthers() {
        int ended = sessions.endOthers(currentUser.id(), currentUser.caller().credentialId());

        return Responses.of(Result.ok(ended), "Other sessions ended!");
    }

    @DELETE
    @Path("/me/{id}")
    @Idempotent
    @RunOnVirtualThread
    @RequiresSession(personal = true)
    @Operation(summary = "End one of your sessions")
    @APIResponse(responseCode = "200", description = "The session ended")
    @APIResponse(responseCode = "404", description = "You have no such session")
    public RestResponse<Answer<Void>> endMine(@PathParam("id") UUID id) {
        return Responses.of(sessions.end(currentUser.id(), id), "Session ended!");
    }
}
