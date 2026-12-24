package org.janus.modules.oauth.adapter.in.web;

import io.smallrye.common.annotation.RunOnVirtualThread;
import jakarta.annotation.security.PermitAll;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.HeaderParam;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.HttpHeaders;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.MultivaluedMap;
import jakarta.ws.rs.core.Response;
import lombok.RequiredArgsConstructor;
import org.janus.modules.oauth.port.in.token.IIntrospectTokenUseCase;

@Path("/oauth2/introspect")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_FORM_URLENCODED)
@RequiredArgsConstructor
public class TokenIntrospectionController {

    private final IIntrospectTokenUseCase introspectToken;
    private final ApplicationRequests requests;

    @POST
    @PermitAll
    @RunOnVirtualThread
    public Response introspect(
            @HeaderParam(HttpHeaders.AUTHORIZATION) String authorization, MultivaluedMap<String, String> form) {
        return requests.answer(authorization, form,
                (client, parameters) -> introspectToken.execute(client, parameters.get("token")));
    }
}
