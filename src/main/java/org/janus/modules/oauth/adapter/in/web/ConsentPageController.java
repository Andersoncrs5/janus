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
import org.janus.modules.authentication.application.dto.auth.OpenedSession;
import org.janus.modules.oauth.application.dto.login.AuthorizationRequest;
import org.janus.modules.oauth.application.dto.login.ShownConsent;
import org.janus.modules.oauth.port.in.login.IAuthorizeUseCase;
import org.janus.shared.infrastructure.web.page.FromOwnPages;
import org.jboss.resteasy.reactive.RestForm;

import java.util.UUID;

/**
 * Takes what the user answers when an application wants something.
 */
@Path("/oauth2/consent")
@Produces(MediaType.TEXT_HTML)
@RequiredArgsConstructor
public class ConsentPageController {

    private final IAuthorizeUseCase authorize;
    private final BrowserLogin login;
    private final AuthorizationResponses responses;

    /**
     * @param query the parameters that the application sent
     * @param user  who the page asked
     * @param scope what the page showed
     */
    @POST
    @FromOwnPages
    @PermitAll
    @RunOnVirtualThread
    public Response decide(
            @RestForm("request") @NotNull String query,
            @RestForm @NotNull UUID user,
            @RestForm @NotNull String scope,
            @RestForm @NotNull String decision
    ) {
        AuthorizationRequest request = OAuthParameters.parse(query).authorizationRequest();
        OpenedSession opened = login.session();
        if (opened == null) {
            return responses.of(authorize.execute(request, null), query, false);
        }
        return responses.of(decision.equals("allow")
                ? authorize.allow(request, opened, new ShownConsent(user, OAuthParameters.split(scope)))
                : authorize.deny(request), query, true);
    }
}
