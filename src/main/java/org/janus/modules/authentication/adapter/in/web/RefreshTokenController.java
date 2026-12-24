package org.janus.modules.authentication.adapter.in.web;

import io.smallrye.common.annotation.RunOnVirtualThread;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.DELETE;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import lombok.RequiredArgsConstructor;
import org.janus.modules.authentication.port.in.refreshtoken.IDeleteRefreshTokenByIdUseCase;
import org.janus.modules.authentication.port.in.refreshtoken.IRevokeAllRefreshTokensByUserIdUseCase;
import org.janus.shared.domain.result.Result;
import org.janus.shared.infrastructure.idempotency.Idempotent;
import org.janus.shared.infrastructure.security.access.CurrentUser;
import org.janus.shared.infrastructure.security.access.RequiresPermission;
import org.janus.shared.infrastructure.web.Responses;

import java.util.UUID;

@Path("/v1/refresh-token")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
@ApplicationScoped
@RequiredArgsConstructor
public class RefreshTokenController {

    private final IRevokeAllRefreshTokensByUserIdUseCase revokeAllTokens;
    private final IDeleteRefreshTokenByIdUseCase deleteRefreshToken;
    private final CurrentUser currentUser;

    @DELETE
    @Path("/me")
    @Idempotent
    @RunOnVirtualThread
    @RequiresPermission("refresh-tokens:revoke")
    public Response revokeAllByAuthenticatedUser() {
        Result<Integer> result = revokeAllTokens.execute(currentUser.id());

        return Responses.of(result, "All refresh tokens revoked!");
    }

    @DELETE
    @Path("/{id}")
    @Idempotent
    @RunOnVirtualThread
    @RequiresPermission("refresh-tokens:delete")
    public Response deleteById(@PathParam("id") UUID id) {
        Result<Void> result = deleteRefreshToken.execute(id);

        return Responses.of(result, "Refresh token deleted!");
    }
}
