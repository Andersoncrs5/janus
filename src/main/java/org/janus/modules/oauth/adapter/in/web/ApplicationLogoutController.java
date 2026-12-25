package org.janus.modules.oauth.adapter.in.web;

import io.smallrye.common.annotation.RunOnVirtualThread;
import jakarta.annotation.security.PermitAll;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.MultivaluedMap;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.UriInfo;
import lombok.RequiredArgsConstructor;
import org.eclipse.microprofile.openapi.annotations.Operation;
import org.janus.modules.oauth.port.in.logout.ILogOutUseCase;
import org.janus.shared.infrastructure.web.page.Pages;

import java.util.Objects;

/**
 * Where the applications send their users to log out (OpenID Connect RP-Initiated Logout 1.0).
 */
@Path("/oauth2/logout")
@Produces(MediaType.TEXT_HTML)
@RequiredArgsConstructor
public class ApplicationLogoutController {

    private final ILogOutUseCase logOut;
    private final BrowserLogin login;
    private final LogoutResponses responses;
    private final Pages pages;

    @GET
    @PermitAll
    @RunOnVirtualThread
    @Operation(hidden = true)
    public Response open(@Context UriInfo uri) {
        String query = Objects.requireNonNullElse(uri.getRequestUri().getRawQuery(), "");
        return responses.of(
                logOut.execute(OAuthParameters.parse(query).logoutRequest(), login.session()), query, false);
    }

    /**
     * Some applications send a form. The browser does not bring its login with the form of another site, so it starts
     * again without it.
     */
    @POST
    @Consumes(MediaType.APPLICATION_FORM_URLENCODED)
    @PermitAll
    @RunOnVirtualThread
    @Operation(hidden = true)
    public Response openWithForm(MultivaluedMap<String, String> form) {
        return pages.redirect("/oauth2/logout?" + new OAuthParameters(form).toQuery());
    }
}
