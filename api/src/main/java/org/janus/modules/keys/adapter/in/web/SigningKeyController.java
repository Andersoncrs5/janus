package org.janus.modules.keys.adapter.in.web;

import io.smallrye.common.annotation.RunOnVirtualThread;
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
import org.janus.modules.keys.application.dto.key.SigningKeyDTO;
import org.janus.modules.keys.domain.entity.SigningKeyEntity;
import org.janus.modules.keys.port.in.key.IFindSigningKeysUseCase;
import org.janus.modules.keys.port.in.key.IManageSigningKeysUseCase;
import org.janus.shared.domain.result.Result;
import org.janus.shared.infrastructure.security.access.RequiresPermission;
import org.janus.shared.infrastructure.web.Answer;
import org.janus.shared.infrastructure.web.Idempotent;
import org.janus.shared.infrastructure.web.Responses;
import org.jboss.resteasy.reactive.RestResponse;

import java.util.List;

@Tag(name = "Signing keys")
@Path("/v1/signing-key")
@Produces(MediaType.APPLICATION_JSON)
@RequiredArgsConstructor
public class SigningKeyController {

    private final IFindSigningKeysUseCase findKeys;
    private final IManageSigningKeysUseCase manageKeys;

    @GET
    @RunOnVirtualThread
    @RequiresPermission("signing-keys:read")
    @Operation(summary = "List the signing keys")
    @APIResponse(responseCode = "200", description = "The keys, without their secret half")
    public RestResponse<Answer<List<SigningKeyDTO>>> findAll() {
        return Responses.of(Result.ok(findKeys.execute()), "Signing keys");
    }

    @POST
    @Idempotent
    @RunOnVirtualThread
    @RequiresPermission("signing-keys:rotate")
    @Operation(summary = "Create the next signing key",
            description = "It starts to sign after a while, when everybody knows its public half.")
    @APIResponse(responseCode = "201", description = "The new key")
    @APIResponse(responseCode = "409", description = "There is already a new key that did not start to sign")
    public RestResponse<Answer<SigningKeyDTO>> rotate() {
        Result<SigningKeyEntity> result = manageKeys.rotate();

        return Responses.of(result, key -> find(key.getKid()), "New signing key published!");
    }

    @DELETE
    @Path("/{kid}")
    @Idempotent
    @RunOnVirtualThread
    @RequiresPermission(value = "signing-keys:revoke", recent = true)
    @Operation(summary = "Revoke a signing key",
            description = "Every token that it signed stops working. For a key that leaked.")
    @APIResponse(responseCode = "204", description = "The key does not count anymore")
    @APIResponse(responseCode = "404", description = "There is no such key")
    @APIResponse(responseCode = "409", description = "The key is already revoked")
    public RestResponse<Answer<Void>> revoke(@PathParam("kid") String kid) {
        return Responses.of(manageKeys.revoke(kid), "Signing key revoked!");
    }

    private SigningKeyDTO find(String kid) {
        return findKeys.execute().stream().filter(key -> key.kid().equals(kid)).findFirst().orElseThrow();
    }
}
