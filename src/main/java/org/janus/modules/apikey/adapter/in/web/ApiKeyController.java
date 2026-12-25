package org.janus.modules.apikey.adapter.in.web;

import io.smallrye.common.annotation.RunOnVirtualThread;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.ws.rs.BeanParam;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.DELETE;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import lombok.RequiredArgsConstructor;
import org.janus.modules.apikey.application.dto.key.ApiKeyDTO;
import org.janus.modules.apikey.application.dto.key.ApiKeyFilterDTO;
import org.janus.modules.apikey.application.dto.key.CreateApiKeyDTO;
import org.janus.modules.apikey.application.dto.key.NewApiKeyDTO;
import org.janus.modules.apikey.port.in.key.IAdministerApiKeysUseCase;
import org.janus.modules.apikey.port.in.key.ICreateApiKeyUseCase;
import org.janus.modules.apikey.port.in.key.IManageApiKeysUseCase;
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

@Path("/v1/api-key")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
@RequiredArgsConstructor
public class ApiKeyController {

    private final ICreateApiKeyUseCase createApiKey;
    private final IManageApiKeysUseCase apiKeys;
    private final IAdministerApiKeysUseCase administration;
    private final CurrentUser currentUser;

    @POST
    @Idempotent
    @RunOnVirtualThread
    @RequiresPermission(value = "api-keys:create", recent = true)
    public RestResponse<Answer<NewApiKeyDTO>> create(@NotNull @Valid CreateApiKeyDTO dto) {
        return Responses.of(createApiKey.execute(dto, currentUser.caller()), "Keep the key now: nobody can show it again!");
    }

    @GET
    @RunOnVirtualThread
    @RequiresPermission("api-keys:read")
    public RestResponse<Page<ApiKeyDTO>> findAll(@Valid @BeanParam ApiKeyFilterDTO filter) {
        return Responses.page(Result.ok(administration.find(filter)), ApiKeyDTO::of);
    }

    @DELETE
    @Path("/{id}")
    @Idempotent
    @RunOnVirtualThread
    @RequiresPermission("api-keys:revoke")
    public RestResponse<Answer<Void>> revoke(@PathParam("id") UUID id) {
        return Responses.of(administration.revoke(id, currentUser.caller()), "API key revoked!");
    }

    @GET
    @Path("/me")
    @RunOnVirtualThread
    @RequiresSession
    public RestResponse<Answer<List<ApiKeyDTO>>> findMine() {
        List<ApiKeyDTO> mine = apiKeys.find(currentUser.id()).stream().map(ApiKeyDTO::of).toList();
        return Responses.of(Result.ok(mine), "API keys found!");
    }

    @DELETE
    @Path("/me/{id}")
    @Idempotent
    @RunOnVirtualThread
    @RequiresSession
    public RestResponse<Answer<Void>> revokeMine(@PathParam("id") UUID id) {
        return Responses.of(apiKeys.revoke(currentUser.id(), id), "API key revoked!");
    }
}
