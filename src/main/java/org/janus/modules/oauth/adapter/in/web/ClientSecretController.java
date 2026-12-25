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
    public RestResponse<Answer<Void>> remove(@PathParam("id") UUID id, @PathParam("secretId") UUID secretId) {
        return Responses.of(secrets.remove(id, secretId, currentUser.caller()), "Secret removed!");
    }
}
