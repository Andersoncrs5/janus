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
import org.janus.modules.authentication.application.dto.auth.LoginOutcome;
import org.janus.modules.authentication.port.in.auth.ILoginWithProviderUseCase;
import org.janus.modules.social.domain.visit.Arrival;
import org.janus.modules.social.domain.visit.Errand;
import org.janus.modules.social.domain.visit.ProviderAnswer;
import org.janus.modules.social.port.in.login.IVisitProviderUseCase;
import org.janus.shared.domain.result.Result;
import org.janus.shared.domain.security.SecretTokens;
import org.janus.shared.infrastructure.http.FormEncoding;
import org.janus.shared.infrastructure.limits.StrictlyLimited;
import org.janus.shared.infrastructure.web.CurrentClient;
import org.janus.shared.infrastructure.web.Responses;
import org.janus.shared.infrastructure.web.page.Link;
import org.janus.shared.infrastructure.web.page.Pages;
import org.janus.shared.infrastructure.web.page.SiteCookies;
import org.jboss.resteasy.reactive.RestForm;
import org.jboss.resteasy.reactive.RestPath;
import org.jboss.resteasy.reactive.RestQuery;

import java.net.URI;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Where people log in with the account that they have at another system. They leave from here and come back here.
 */
@Path("/login/with/{provider}")
@Produces(MediaType.TEXT_HTML)
@RequiredArgsConstructor
public class ProviderLoginController {

    /**
     * What tells this browser from any other when it comes back. All its tabs share it.
     */
    private static final String VISIT = "janus-visit";

    /**
     * In seconds, and longer than a visit may take.
     */
    private static final int COOKIE_LIFETIME = 60 * 60;

    private final IVisitProviderUseCase visitProvider;
    private final ILoginWithProviderUseCase login;
    private final LoginAnswers answers;
    private final SiteCookies cookies;
    private final CurrentClient client;
    private final Pages pages;

    @GET
    @RunOnVirtualThread
    @PermitAll
    @StrictlyLimited
    public Response leave(
            @RestPath String provider, @RestQuery("continue") String next, @RestQuery String stay) {
        Visit visit = Visit.of(next, stay);
        String secret = cookies.read(VISIT).orElseGet(SecretTokens::generate);
        Result<URI> address = visitProvider.leave(provider, new Errand(visit.next(), visit.stay(), null), secret);
        return address.isSuccess()
                ? Response.fromResponse(pages.leave("One moment", address.getData().toString(), false))
                        .cookie(cookies.write(VISIT, secret, COOKIE_LIFETIME))
                        .build()
                : refuse(address, visit.destination().after("/login"));
    }

    @GET
    @Path("/callback")
    @RunOnVirtualThread
    @PermitAll
    @StrictlyLimited
    public Response comeBack(
            @RestPath String provider,
            @RestQuery String state,
            @RestQuery String code,
            @RestQuery String error,
            @RestQuery String user
    ) {
        Result<Arrival> arrival = visitProvider.comeBack(provider,
                new ProviderAnswer(state, code, error, user), cookies.read(VISIT).orElse(null));
        if (arrival.isFailure()) {
            return refuse(arrival, "/login");
        }
        Errand errand = arrival.getData().errand();
        Visit visit = new Visit(errand.destination(), errand.staysLoggedIn());
        Result<LoginOutcome> outcome =
                arrival.getData().profile().flatMap(profile -> login.execute(profile, client.info()));
        return outcome.isSuccess()
                ? answers.to(outcome.getData(), visit)
                : refuse(outcome, visit.destination().after("/login"));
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

    private Response refuse(Result<?> result, String loginPage) {
        return result.getStatus() == 404
                ? Responses.problem(404, result.getError())
                : pages.notice(result.getStatus(), "That did not work", result.getError(),
                        new Link("Log in", loginPage));
    }
}
