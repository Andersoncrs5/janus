package org.janus.modules.oauth.adapter.in.web;

import io.quarkus.qute.CheckedTemplate;
import io.quarkus.qute.TemplateInstance;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.ws.rs.core.HttpHeaders;
import jakarta.ws.rs.core.Response;
import lombok.RequiredArgsConstructor;
import org.janus.modules.authorization.domain.entity.PermissionEntity;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.modules.oauth.application.dto.login.AuthorizationOutcome;
import org.janus.modules.oauth.domain.entity.OAuthClientEntity;
import org.janus.modules.oauth.domain.scope.OidcScope;
import org.janus.shared.infrastructure.web.Responses;
import org.janus.shared.infrastructure.web.page.Pages;

import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Shows the user what comes next in a login to an application.
 */
@ApplicationScoped
@RequiredArgsConstructor
public class AuthorizationResponses {

    private final Pages pages;

    /**
     * @param application who wants something
     * @param destination the site or the app where the user goes after this
     * @param request     the parameters that the application sent
     * @param another     where somebody else logs in
     * @param scope       everything that the user gives, for the answer
     */
    @CheckedTemplate(basePath = "oauth", defaultName = CheckedTemplate.HYPHENATED_ELEMENT_NAME)
    record Consent(
            OAuthClientEntity application,
            String destination,
            UserEntity user,
            String request,
            String another,
            String scope,
            List<OidcScope> scopes,
            List<PermissionEntity> permissions
    ) implements TemplateInstance {
    }

    /**
     * @param query     the parameters that the application sent
     * @param afterForm whether the user answered a question. A browser does not take a form to another site, not even
     *                  through a redirect
     */
    Response of(AuthorizationOutcome outcome, String query, boolean afterForm) {
        return switch (outcome) {
            case AuthorizationOutcome.Stopped(String problem) -> Responses.problem(400, problem);
            case AuthorizationOutcome.Answered answered -> goBack(urlOf(answered), afterForm);
            case AuthorizationOutcome.LoginNeeded() -> pages.redirect("/login?continue=" + pathOf(query));
            case AuthorizationOutcome.ConsentNeeded consent -> ask(consent, query);
        };
    }

    private Response ask(AuthorizationOutcome.ConsentNeeded needed, String query) {
        OAuthClientEntity application = needed.client();
        return pages.show(200, application.getName() + " wants to use your account", new Consent(
                application,
                destinationOf(URI.create(needed.redirectUri())),
                needed.user(),
                query,
                "/login?switch=true&continue=" + pathOf(query),
                String.join(" ", needed.scopes()),
                OidcScope.in(needed.scopes()),
                needed.permissions()));
    }

    private static String destinationOf(URI uri) {
        return uri.getScheme().startsWith("http") ? uri.getHost() : uri.getScheme();
    }

    private static String pathOf(String query) {
        return encode("/oauth2/authorize?" + query);
    }

    /**
     * A browser may not open an app on the device without a click of the user, so a page has the link.
     */
    private Response goBack(String url, boolean afterForm) {
        return afterForm || !url.startsWith("http")
                ? pages.goOn("Going back to the application", url)
                : Response.seeOther(URI.create(url)).header(HttpHeaders.CACHE_CONTROL, "no-store").build();
    }

    private static String urlOf(AuthorizationOutcome.Answered answered) {
        String uri = answered.redirectUri();
        return uri + (uri.contains("?") ? "&" : "?") + answered.parameters().entrySet().stream()
                .map(parameter -> parameter.getKey() + "=" + encode(parameter.getValue()))
                .collect(Collectors.joining("&"));
    }

    /**
     * Writes a space as {@code %20}, because some applications do not know the other way.
     */
    private static String encode(String text) {
        return URLEncoder.encode(text, StandardCharsets.UTF_8).replace("+", "%20");
    }
}
