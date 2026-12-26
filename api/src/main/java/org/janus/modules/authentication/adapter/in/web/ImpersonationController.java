package org.janus.modules.authentication.adapter.in.web;

import io.smallrye.common.annotation.RunOnVirtualThread;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import lombok.RequiredArgsConstructor;
import org.eclipse.microprofile.openapi.annotations.Operation;
import org.eclipse.microprofile.openapi.annotations.responses.APIResponse;
import org.eclipse.microprofile.openapi.annotations.tags.Tag;
import org.janus.modules.authentication.application.dto.impersonation.ImpersonateDTO;
import org.janus.modules.authentication.application.dto.impersonation.ImpersonationDTO;
import org.janus.modules.authentication.port.in.session.IImpersonateUserUseCase;
import org.janus.shared.infrastructure.security.access.CurrentUser;
import org.janus.shared.infrastructure.security.access.RequiresPermission;
import org.janus.shared.infrastructure.web.Answer;
import org.janus.shared.infrastructure.web.CurrentClient;
import org.janus.shared.infrastructure.web.Responses;
import org.jboss.resteasy.reactive.RestResponse;

import java.util.UUID;

@Tag(name = "Sessions")
@Path("/v1/user/{userId}/impersonation")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
@RequiredArgsConstructor
public class ImpersonationController {

    private final IImpersonateUserUseCase impersonateUser;
    private final CurrentUser currentUser;
    private final CurrentClient client;

    @POST
    @RunOnVirtualThread
    @RequiresPermission(value = "users:impersonate", recent = true)
    @Operation(summary = "Act as a user for a short time", description =
            "Gives a token to see what the user sees. All that happens with it is recorded as done by you, and the user "
                    + "reads the reason. It does not work for what changes how the user logs in, and no other system takes "
                    + "it for a login of the user. Log out with it when you are done.")
    @APIResponse(responseCode = "201", description = "The token. There is no refresh token")
    @APIResponse(responseCode = "403", description =
            "The user can do more than you, or is you\n"
            + "The account is not active (`account_not_active`)\n"
            + "The settings do not let anybody act as a user")
    @APIResponse(responseCode = "404", description = "There is no such user")
    public RestResponse<Answer<ImpersonationDTO>> start(
            @PathParam("userId") UUID userId, @NotNull @Valid ImpersonateDTO dto) {
        return Responses.of(impersonateUser.execute(userId, dto.reason(), currentUser.caller(), client.info()),
                "You act as this user now!");
    }
}
