package org.janus.modules.oauth.adapter.in.web;

import io.smallrye.common.annotation.RunOnVirtualThread;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.DELETE;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import lombok.RequiredArgsConstructor;
import org.eclipse.microprofile.openapi.annotations.Operation;
import org.eclipse.microprofile.openapi.annotations.responses.APIResponse;
import org.eclipse.microprofile.openapi.annotations.tags.Tag;
import org.janus.modules.oauth.application.dto.client.ClientSecretDTO;
import org.janus.modules.oauth.application.dto.client.CreateClientSecretDTO;
import org.janus.modules.oauth.application.dto.client.NewClientSecretDTO;
import org.janus.modules.oauth.port.in.client.IManageClientSecretsUseCase;
import org.janus.shared.infrastructure.security.access.CurrentUser;
import org.janus.shared.infrastructure.security.access.RequiresPermission;
import org.janus.shared.infrastructure.web.Answer;
import org.janus.shared.infrastructure.web.Idempotent;
import org.janus.shared.infrastructure.web.Responses;
import org.jboss.resteasy.reactive.RestResponse;

import java.util.List;
import java.util.UUID;

@Tag(name = "Applications")
@Path("/v1/oauth-client/{id}/secret")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
@RequiredArgsConstructor
public class ClientSecretController {

    private final IManageClientSecretsUseCase secrets;
    private final CurrentUser currentUser;

    @GET
    @RunOnVirtualThread
    @RequiresPermission("oauth-clients:read")
    @Operation(summary = "List the secrets of an application")
    @APIResponse(responseCode = "200", description = "The secrets, only with how they start")
    @APIResponse(responseCode = "404", description = "There is no such application")
    public RestResponse<Answer<List<ClientSecretDTO>>> findAll(@PathParam("id") UUID id) {
        return Responses.of(
                secrets.find(id),
                found -> found.stream().map(ClientSecretDTO::of).toList(),
                "Secrets found!");
    }

    @POST
    @Idempotent
    @RunOnVirtualThread
    @RequiresPermission(value = "oauth-clients:update", recent = true)
    @Operation(summary = "Create another secret for an application",
            description = "Two work at the same time, so that nobody has to stop to change them.")
    @APIResponse(responseCode = "201", description = "The secret. Nobody can show it again")
    @APIResponse(responseCode = "403", description = "The application can do more than you")
    @APIResponse(responseCode = "404", description = "There is no such application")
    @APIResponse(responseCode = "409", description =
            "It already has two (`too_many_client_secrets`)\n"
            + "A public application has no secret")
    public RestResponse<Answer<NewClientSecretDTO>> add(
            @PathParam("id") UUID id, @NotNull @Valid CreateClientSecretDTO dto) {
        return Responses.of(
                secrets.add(id, dto, currentUser.caller()), "Keep the secret now: nobody can show it again!");
    }

    @DELETE
    @Path("/{secretId}")
    @Idempotent
    @RunOnVirtualThread
    @RequiresPermission("oauth-clients:update")
    @Operation(summary = "Remove a secret of an application")
    @APIResponse(responseCode = "200", description = "The secret does not work anymore")
    @APIResponse(responseCode = "403", description = "The application can do more than you")
    @APIResponse(responseCode = "404", description = "There is no such application or secret")
    public RestResponse<Answer<Void>> remove(@PathParam("id") UUID id, @PathParam("secretId") UUID secretId) {
        return Responses.of(secrets.remove(id, secretId, currentUser.caller()), "Secret removed!");
    }
}
