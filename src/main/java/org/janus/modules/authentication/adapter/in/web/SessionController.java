package org.janus.modules.authentication.adapter.in.web;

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
import org.janus.modules.authentication.application.dto.session.UserSessionDTO;
import org.janus.modules.authentication.port.in.session.IManageSessionsUseCase;
import org.janus.shared.domain.result.Result;
import org.janus.shared.infrastructure.security.access.CurrentUser;
import org.janus.shared.infrastructure.security.access.RequiresSession;
import org.janus.shared.infrastructure.web.Idempotent;
import org.janus.shared.infrastructure.web.Responses;

import java.util.List;
import java.util.UUID;

@Path("/v1/session")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
@RequiredArgsConstructor
public class SessionController {

    private final IManageSessionsUseCase sessions;
    private final CurrentUser currentUser;

    @GET
    @Path("/me")
    @RunOnVirtualThread
    @RequiresSession
    public Response findMine() {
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
    @RequiresSession
    public Response endOthers() {
        int ended = sessions.endOthers(currentUser.id(), currentUser.caller().credentialId());

        return Responses.of(Result.ok(ended), "Other sessions ended!");
    }

    @DELETE
    @Path("/me/{id}")
    @Idempotent
    @RunOnVirtualThread
    @RequiresSession
    public Response endMine(@PathParam("id") UUID id) {
        return Responses.of(sessions.end(currentUser.id(), id), "Session ended!");
    }
}
