package org.janus.modules.oauth.adapter.in.web;

import io.quarkus.qute.CheckedTemplate;
import io.quarkus.qute.TemplateInstance;
import jakarta.annotation.Nullable;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.ws.rs.core.Response;
import lombok.RequiredArgsConstructor;
import org.janus.modules.authorization.domain.entity.PermissionEntity;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.modules.oauth.application.dto.login.AuthorizationOutcome;
import org.janus.modules.oauth.application.dto.login.AuthorizationOutcome.Step;
import org.janus.modules.oauth.domain.client.ClientUris;
import org.janus.modules.oauth.domain.entity.OAuthClientEntity;
import org.janus.modules.oauth.domain.login.Prompt;
import org.janus.modules.oauth.domain.login.ResponseMode;
import org.janus.modules.oauth.domain.scope.OidcScope;
import org.janus.shared.infrastructure.web.Responses;
import org.janus.shared.infrastructure.web.page.Pages;

import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Shows the user what comes next in a login to an application.
 */
@ApplicationScoped
@RequiredArgsConstructor
public class AuthorizationResponses {

    private static final Map<Step, String> STEPS = Map.of(
            Step.LOG_IN, "/login?continue=",
            Step.SWITCH_USER, "/login?switch=true&continue=",
            Step.CONFIRM_LOGIN, "/login/confirm?continue=",
            Step.USE_TWO_FACTORS, "/login/confirm?factors=2&continue=",
            Step.CHOOSE_ACCOUNT, "/login/account?continue=",
            Step.REGISTER, "/register?continue=");
    private static final Set<Step> LOGINS = Set.of(Step.LOG_IN, Step.SWITCH_USER);
    /**
     * What the user has already done when the browser comes back.
     */
    private static final Set<String> DONE = Set.of(
            Prompt.CREATE.getValue(), Prompt.SELECT_ACCOUNT.getValue());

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
            case AuthorizationOutcome.Answered answered -> goBack(answered, afterForm);
            case AuthorizationOutcome.UserNeeded(Step step, String mark) ->
                    pages.redirect(urlOf(step, OAuthParameters.parse(query), mark));
            case AuthorizationOutcome.ConsentNeeded consent -> ask(consent, query);
        };
    }

    private static String urlOf(Step step, OAuthParameters request, @Nullable String mark) {
        String prompts = request.words("prompt").stream()
                .filter(prompt -> !DONE.contains(prompt))
                .collect(Collectors.joining(" "));
        String next = request.with("prompt", prompts.isEmpty() ? null : prompts).with("login_since", mark).toQuery();
        String hint = request.get("login_hint");
        return STEPS.get(step) + pathOf(next)
                + (LOGINS.contains(step) && hint != null ? "&login_hint=" + encode(hint) : "");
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

    private Response goBack(AuthorizationOutcome.Answered answered, boolean afterForm) {
        String title = "Going back to the application";
        if (answered.mode() == ResponseMode.FORM_POST) {
            return pages.send(title, answered.redirectUri(), answered.parameters());
        }
        return pages.leave(title, urlOf(answered), afterForm);
    }

    private static String urlOf(AuthorizationOutcome.Answered answered) {
        return answered.mode() == ResponseMode.FRAGMENT
                ? answered.redirectUri() + "#" + ClientUris.queryOf(answered.parameters())
                : ClientUris.withQuery(answered.redirectUri(), answered.parameters());
    }

    private static String encode(String text) {
        return URLEncoder.encode(text, StandardCharsets.UTF_8);
    }
}
