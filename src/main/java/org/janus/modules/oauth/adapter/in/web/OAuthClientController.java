package org.janus.modules.oauth.adapter.in.web;

import io.smallrye.common.annotation.RunOnVirtualThread;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.ws.rs.BeanParam;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.DELETE;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.PUT;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import lombok.RequiredArgsConstructor;
import org.janus.modules.oauth.application.dto.client.NewOAuthClientDTO;
import org.janus.modules.oauth.application.dto.client.OAuthClientDTO;
import org.janus.modules.oauth.application.dto.client.OAuthClientFilterDTO;
import org.janus.modules.oauth.application.dto.client.OAuthClientSettingsDTO;
import org.janus.modules.oauth.application.mapper.OAuthClientMapper;
import org.janus.modules.oauth.port.in.client.ICreateOAuthClientUseCase;
import org.janus.modules.oauth.port.in.client.IManageOAuthClientsUseCase;
import org.janus.shared.domain.page.Page;
import org.janus.shared.domain.result.Result;
import org.janus.shared.infrastructure.security.access.CurrentUser;
import org.janus.shared.infrastructure.security.access.RequiresPermission;
import org.janus.shared.infrastructure.web.Answer;
import org.janus.shared.infrastructure.web.Idempotent;
import org.janus.shared.infrastructure.web.Responses;
import org.jboss.resteasy.reactive.RestResponse;

import java.util.UUID;

@Path("/v1/oauth-client")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
@RequiredArgsConstructor
public class OAuthClientController {

    private final ICreateOAuthClientUseCase createClient;
    private final IManageOAuthClientsUseCase clients;
    private final OAuthClientMapper mapper;
    private final CurrentUser currentUser;

    @POST
    @Idempotent
    @RunOnVirtualThread
    @RequiresPermission(value = "oauth-clients:create", recent = true)
    public RestResponse<Answer<NewOAuthClientDTO>> create(@NotNull @Valid OAuthClientSettingsDTO settings) {
        return Responses.of(
                createClient.execute(settings, currentUser.caller()), "Keep the secret now: nobody can show it again!");
    }

    @GET
    @RunOnVirtualThread
    @RequiresPermission("oauth-clients:read")
    public RestResponse<Page<OAuthClientDTO>> findAll(@Valid @BeanParam OAuthClientFilterDTO filter) {
        return Responses.page(Result.ok(clients.find(filter)), mapper::toDTO);
    }

    @GET
    @Path("/{id}")
    @RunOnVirtualThread
    @RequiresPermission("oauth-clients:read")
    public RestResponse<Answer<OAuthClientDTO>> find(@PathParam("id") UUID id) {
        return Responses.of(clients.findById(id), mapper::toDTO, "Application found!");
    }

    @PUT
    @Path("/{id}")
    @Idempotent
    @RunOnVirtualThread
    @RequiresPermission(value = "oauth-clients:update", recent = true)
    public RestResponse<Answer<OAuthClientDTO>> update(
            @PathParam("id") UUID id, @NotNull @Valid OAuthClientSettingsDTO settings) {
        return Responses.of(clients.update(id, settings, currentUser.caller()), mapper::toDTO, "Application updated!");
    }

    @DELETE
    @Path("/{id}")
    @Idempotent
    @RunOnVirtualThread
    @RequiresPermission(value = "oauth-clients:delete", recent = true)
    public RestResponse<Answer<Void>> delete(@PathParam("id") UUID id) {
        return Responses.of(clients.delete(id, currentUser.caller()), "Application deleted!");
    }
}
