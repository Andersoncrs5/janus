package org.janus.modules.keys.adapter.in.web;

import io.smallrye.common.annotation.RunOnVirtualThread;
import jakarta.ws.rs.DELETE;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import lombok.RequiredArgsConstructor;
import org.janus.modules.keys.application.dto.key.SigningKeyDTO;
import org.janus.modules.keys.domain.entity.SigningKeyEntity;
import org.janus.modules.keys.port.in.key.IFindSigningKeysUseCase;
import org.janus.modules.keys.port.in.key.IManageSigningKeysUseCase;
import org.janus.shared.domain.result.Result;
import org.janus.shared.infrastructure.security.access.RequiresPermission;
import org.janus.shared.infrastructure.web.Idempotent;
import org.janus.shared.infrastructure.web.Responses;

@Path("/v1/signing-key")
@Produces(MediaType.APPLICATION_JSON)
@RequiredArgsConstructor
public class SigningKeyController {

    private final IFindSigningKeysUseCase findKeys;
    private final IManageSigningKeysUseCase manageKeys;

    @GET
    @RunOnVirtualThread
    @RequiresPermission("signing-keys:read")
    public Response findAll() {
        return Responses.of(Result.ok(findKeys.execute()), "Signing keys");
    }

    @POST
    @Idempotent
    @RunOnVirtualThread
    @RequiresPermission("signing-keys:rotate")
    public Response rotate() {
        Result<SigningKeyEntity> result = manageKeys.rotate();

        return Responses.of(result, key -> find(key.getKid()), "New signing key published!");
    }

    @DELETE
    @Path("/{kid}")
    @Idempotent
    @RunOnVirtualThread
    @RequiresPermission(value = "signing-keys:revoke", recent = true)
    public Response revoke(@PathParam("kid") String kid) {
        return Responses.of(manageKeys.revoke(kid), "Signing key revoked!");
    }

    private SigningKeyDTO find(String kid) {
        return findKeys.execute().stream().filter(key -> key.kid().equals(kid)).findFirst().orElseThrow();
    }
}
