package org.janus.modules.oauth.adapter.in.web;

import io.smallrye.common.annotation.RunOnVirtualThread;
import jakarta.annotation.security.PermitAll;
import jakarta.validation.constraints.NotNull;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import lombok.RequiredArgsConstructor;
import org.janus.modules.oauth.port.in.logout.ILogOutUseCase;
import org.janus.shared.infrastructure.web.page.FromOwnPages;
import org.jboss.resteasy.reactive.RestForm;

/**
 * Takes what the user answers when an application wants to log them out.
 */
@Path("/oauth2/logout/confirm")
@Produces(MediaType.TEXT_HTML)
@RequiredArgsConstructor
public class ApplicationLogoutPageController {

    private final ILogOutUseCase logOut;
    private final BrowserLogin login;
    private final LogoutResponses responses;

    /**
     * @param query the parameters that the application sent
     */
    @POST
    @FromOwnPages
    @PermitAll
    @RunOnVirtualThread
    public Response logOut(@RestForm("request") @NotNull String query) {
        return responses.of(
                logOut.confirm(OAuthParameters.parse(query).logoutRequest(), login.session()), query, true);
    }
}
