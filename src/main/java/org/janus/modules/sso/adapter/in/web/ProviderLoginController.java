package org.janus.modules.sso.adapter.in.web;

import io.smallrye.common.annotation.RunOnVirtualThread;
import jakarta.annotation.security.PermitAll;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import lombok.RequiredArgsConstructor;
import org.eclipse.microprofile.openapi.annotations.Operation;
import org.janus.modules.authentication.application.dto.auth.LoginOutcome;
import org.janus.modules.authentication.port.in.auth.ILoginWithProviderUseCase;
import org.janus.modules.social.domain.entity.SocialLoginEntity;
import org.janus.modules.social.domain.profile.SocialProfile;
import org.janus.modules.social.domain.visit.Arrival;
import org.janus.modules.social.domain.visit.Errand;
import org.janus.modules.social.domain.visit.ProviderAnswer;
import org.janus.modules.social.port.in.login.IManageSocialLoginsUseCase;
import org.janus.shared.domain.result.Result;
import org.janus.shared.infrastructure.http.FormEncoding;
import org.janus.shared.infrastructure.limits.StrictlyLimited;
import org.janus.shared.infrastructure.web.CurrentClient;
import org.janus.shared.infrastructure.web.page.Link;
import org.janus.shared.infrastructure.web.page.Pages;
import org.jboss.resteasy.reactive.RestForm;
import org.jboss.resteasy.reactive.RestPath;
import org.jboss.resteasy.reactive.RestQuery;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Where people log in with the account that they have at another system. They leave from here and come back here.
 */
@Path("/login/with/{provider}")
@Produces(MediaType.TEXT_HTML)
@RequiredArgsConstructor
public class ProviderLoginController {

    private static final String LOG_IN = "Log in";

    private final ILoginWithProviderUseCase login;
    private final IManageSocialLoginsUseCase socialLogins;
    private final ProviderVisits visits;
    private final LoginAnswers answers;
    private final CurrentBrowser browser;
    private final CurrentClient client;
    private final Pages pages;

    @GET
    @RunOnVirtualThread
    @PermitAll
    @StrictlyLimited
    @Operation(hidden = true)
    public Response leave(
            @RestPath String provider, @RestQuery("continue") String next, @RestQuery String stay) {
        Visit visit = Visit.of(next, stay);
        return visits.leave(provider, new Errand(visit.next(), visit.stay(), null), false, logInTo(visit));
    }

    @GET
    @Path("/callback")
    @RunOnVirtualThread
    @PermitAll
    @StrictlyLimited
    @Operation(hidden = true)
    public Response comeBack(
            @RestPath String provider,
            @RestQuery String state,
            @RestQuery String code,
            @RestQuery String error,
            @RestQuery String user
    ) {
        Result<Arrival> arrival = visits.comeBack(provider, new ProviderAnswer(state, code, error, user));
        if (arrival.isFailure()) {
            return visits.refuse(arrival, new Link(LOG_IN, "/login"));
        }
        Errand errand = arrival.getData().errand();
        Result<SocialProfile> profile = arrival.getData().profile();
        return errand.linkTo() == null
                ? logIn(profile, new Visit(errand.destination(), errand.staysLoggedIn()))
                : link(profile, errand.linkTo());
    }

    private Response logIn(Result<SocialProfile> profile, Visit visit) {
        Result<LoginOutcome> outcome = profile.flatMap(person -> login.execute(person, client.info()));
        return outcome.isSuccess()
                ? answers.to(outcome.getData(), visit)
                : visits.refuse(outcome, logInTo(visit));
    }

    /**
     * Gives the user another way to log in, if it is still them who is in this browser.
     */
    private Response link(Result<SocialProfile> profile, UUID userId) {
        boolean isUser = browser.session().filter(opened -> opened.user().getId().equals(userId)).isPresent();
        Result<SocialLoginEntity> added = isUser
                ? profile.flatMap(person -> socialLogins.add(userId, person))
                : Result.forbidden("You are not logged in as the user who wanted to add this login");
        return added.isSuccess()
                ? pages.redirect(SocialLoginsPageController.PAGE.path())
                : visits.refuse(added, SocialLoginsPageController.BACK);
    }

    private static Link logInTo(Visit visit) {
        return new Link(LOG_IN, visit.destination().after("/login"));
    }

    /**
     * Apple brings people back with a form. No browser sends the cookies of this site with a form of another one, but
     * it does when it follows the redirect.
     */
    @POST
    @Path("/callback")
    @Consumes(MediaType.APPLICATION_FORM_URLENCODED)
    @RunOnVirtualThread
    @PermitAll
    @StrictlyLimited
    @Operation(hidden = true)
    public Response comeBackWithForm(
            @RestPath String provider,
            @RestForm String state,
            @RestForm String code,
            @RestForm String error,
            @RestForm String user
    ) {
        Map<String, String> answer = new LinkedHashMap<>();
        answer.put("code", code);
        answer.put("state", state);
        answer.put("error", error);
        answer.put("user", user);
        return pages.redirect(FormEncoding.append(
                "/login/with/%s/callback".formatted(FormEncoding.encode(provider)), answer));
    }
}
