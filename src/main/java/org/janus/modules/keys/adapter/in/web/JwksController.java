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
import org.janus.modules.keys.port.in.key.IFindPublicKeysUseCase;

import java.util.Map;

/**
 * Publishes the keys that verify the tokens of the application.
 */
@Path("/.well-known/jwks.json")
@Produces(MediaType.APPLICATION_JSON)
@RequiredArgsConstructor
public class JwksController {

    private static final String CACHE_CONTROL = "public, max-age=600";

    private final IFindPublicKeysUseCase findPublicKeys;

    @GET
    @PermitAll
    @RunOnVirtualThread
    public Response get() {
        return Response.ok(Map.of("keys", findPublicKeys.execute()))
                .header(HttpHeaders.CACHE_CONTROL, CACHE_CONTROL)
                .build();
    }
}
