package org.janus.modules.keys.adapter.in.web;

import io.smallrye.common.annotation.RunOnVirtualThread;
import jakarta.annotation.security.PermitAll;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.HttpHeaders;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import lombok.RequiredArgsConstructor;
import org.eclipse.microprofile.openapi.annotations.Operation;
import org.eclipse.microprofile.openapi.annotations.media.Content;
import org.eclipse.microprofile.openapi.annotations.media.Schema;
import org.eclipse.microprofile.openapi.annotations.responses.APIResponse;
import org.eclipse.microprofile.openapi.annotations.tags.Tag;
import org.janus.modules.keys.port.in.key.IFindPublicKeysUseCase;

import java.util.Map;

/**
 * Publishes the keys that verify the tokens of the application.
 */
@Tag(name = "OAuth 2.0 and OpenID Connect")
@Path("/.well-known/jwks.json")
@Produces(MediaType.APPLICATION_JSON)
@RequiredArgsConstructor
public class JwksController {

    private static final String CACHE_CONTROL = "public, max-age=600";

    private final IFindPublicKeysUseCase findPublicKeys;

    @GET
    @PermitAll
    @RunOnVirtualThread
    @Operation(summary = "Find the public keys that check the tokens")
    @APIResponse(responseCode = "200", description = "The keys. Ask again when a token has a `kid` that is not here",
            content = @Content(schema = @Schema(ref = "PublicKeys")))
    public Response get() {
        return Response.ok(Map.of("keys", findPublicKeys.execute()))
                .header(HttpHeaders.CACHE_CONTROL, CACHE_CONTROL)
                .build();
    }
}
