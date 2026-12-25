package org.janus.modules.sso.adapter.in.web;

import io.quarkus.qute.CheckedTemplate;
import io.quarkus.qute.TemplateInstance;
import io.smallrye.common.annotation.RunOnVirtualThread;
import jakarta.annotation.Nullable;
import jakarta.annotation.security.PermitAll;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import lombok.RequiredArgsConstructor;
import org.janus.modules.authentication.application.dto.auth.CompleteLoginDTO;
import org.janus.modules.authentication.application.dto.auth.LoginOutcome;
import org.janus.modules.authentication.application.dto.auth.LoginUserDTO;
import org.janus.modules.authentication.application.dto.auth.OpenedSession;
import org.janus.modules.authentication.port.in.auth.ICompleteLoginUseCase;
import org.janus.modules.authentication.port.in.auth.ILoginUseCase;
import org.janus.modules.authentication.port.in.auth.ILoginWithPasskeyUseCase;
import org.janus.modules.authentication.port.in.auth.IRegisterUseCase;
import org.janus.modules.passkey.application.dto.passkey.AuthenticationCredentialDTO;
import org.janus.modules.sso.port.in.session.INameDestinationUseCase;
import org.janus.shared.domain.result.Result;
import org.janus.shared.infrastructure.limits.StrictlyLimited;
import org.janus.shared.infrastructure.web.CurrentClient;
import org.janus.shared.infrastructure.web.Responses;
import org.janus.shared.infrastructure.web.page.FromOwnPages;
import org.janus.shared.infrastructure.web.page.Link;
import org.janus.shared.infrastructure.web.page.Pages;
import org.jboss.resteasy.reactive.RestForm;
import org.jboss.resteasy.reactive.RestQuery;

import java.time.OffsetDateTime;

/**
 * Where people log in, in this site or in an application that sent them here.
 */
@Path("/login")
@Produces(MediaType.TEXT_HTML)
@RequiredArgsConstructor
public class LoginPageController {

    private static final int EMAIL_SIZE = 320;
    private static final Link CONFIRM_EMAIL = new Link("Send me another link", "/confirm-email");

    private final ILoginUseCase login;
    private final ICompleteLoginUseCase completeLogin;
    private final ILoginWithPasskeyUseCase loginWithPasskey;
    private final IRegisterUseCase register;
    private final INameDestinationUseCase nameDestination;
    private final CurrentBrowser browser;
    private final CurrentClient client;
    private final Pages pages;

    /**
     * What the forms carry from one page to the next.
     *
     * @param next where the user goes after the login
     * @param stay whether they want to stay logged in after the browser closes
     */
    record Visit(String next, boolean stay) {

        static Visit of(@Nullable String next, @Nullable String stay) {
            return new Visit(Destination.of(next).path(), stay != null);
        }
    }

    /**
     * @param application who the user goes on to after the login, if it is not Janus
     * @param register    where people create an account, if they may
     */
    @CheckedTemplate(basePath = "sso", defaultName = CheckedTemplate.HYPHENATED_ELEMENT_NAME)
    record Login(
            Visit visit,
            @Nullable String application,
            @Nullable String register,
            @Nullable String email,
            @Nullable String problem
    ) implements TemplateInstance {
    }

    @CheckedTemplate(basePath = "sso", defaultName = CheckedTemplate.HYPHENATED_ELEMENT_NAME)
    record LoginCode(Visit visit, String mfaToken, @Nullable String problem) implements TemplateInstance {
    }

    /**
     * @param another whether somebody else wants to log in, and not who is logged in already
     * @param hint    the e-mail of the user, when an application knows it
     */
    @GET
    @RunOnVirtualThread
    @PermitAll
    public Response open(
            @RestQuery("continue") String next,
            @RestQuery("switch") boolean another,
            @RestQuery("login_hint") String hint
    ) {
        Visit visit = Visit.of(next, null);
        String email = hint == null || hint.length() > EMAIL_SIZE ? null : hint;
        return !another && browser.session().isPresent()
                ? pages.redirect(visit.next())
                : askToLogIn(200, visit, email, null);
    }

    @POST
    @FromOwnPages
    @RunOnVirtualThread
    @PermitAll
    @StrictlyLimited
    public Response login(
            @RestForm("continue") String next,
            @RestForm String stay,
            @RestForm @NotBlank @Size(max = EMAIL_SIZE) String email,
            @RestForm @NotBlank @Size(max = 128) String password
    ) {
        Visit visit = Visit.of(next, stay);
        Result<LoginOutcome> result = login.execute(new LoginUserDTO(email, password), client.info());
        if (result.isFailure()) {
            return refuse(result, visit, email);
        }
        return switch (result.getData()) {
            case LoginOutcome.Authenticated(OpenedSession opened) -> enter(opened, visit);
            case LoginOutcome.SecondFactorRequired(String mfaToken, OffsetDateTime expiresAt) ->
                    askForCode(200, visit, mfaToken, null);
            case LoginOutcome.EmailNotVerified() -> askToConfirmEmail();
        };
    }

    @POST
    @Path("/code")
    @FromOwnPages
    @RunOnVirtualThread
    @PermitAll
    @StrictlyLimited
    public Response complete(
            @RestForm("continue") String next,
            @RestForm String stay,
            @RestForm @NotBlank @Size(max = 128) String mfaToken,
            @RestForm @NotBlank @Size(max = 40) String code
    ) {
        Visit visit = Visit.of(next, stay);
        Result<OpenedSession> result = completeLogin.execute(new CompleteLoginDTO(mfaToken, code), client.info());
        if (result.isSuccess()) {
            return enter(result.getData(), visit);
        }
        return switch (result.getCode()) {
            case "invalid_code", "too_many_attempts" ->
                    askForCode(result.getStatus(), visit, mfaToken, result.getError());
            default -> refuse(result, visit, null);
        };
    }

    /**
     * The script of the page sends the passkey, and then goes on by itself.
     */
    @POST
    @Path("/passkey")
    @Consumes(MediaType.APPLICATION_JSON)
    @Produces(MediaType.APPLICATION_JSON)
    @FromOwnPages
    @RunOnVirtualThread
    @PermitAll
    @StrictlyLimited
    public Response withPasskey(@RestQuery boolean stay, @NotNull @Valid AuthenticationCredentialDTO credential) {
        Result<OpenedSession> result = loginWithPasskey.execute(credential, client.info());
        return result.isSuccess()
                ? Response.noContent().cookie(browser.keep(result.getData(), stay)).build()
                : Responses.of(result, null);
    }

    private Response enter(OpenedSession opened, Visit visit) {
        Response page = pages.goOn("You are logged in", visit.next());
        return Response.fromResponse(page).cookie(browser.keep(opened, visit.stay())).build();
    }

    private Response refuse(Result<?> result, Visit visit, @Nullable String email) {
        return result.getCode().equals("email_not_verified")
                ? askToConfirmEmail()
                : askToLogIn(result.getStatus(), visit, email, result.getError());
    }

    private Response askToLogIn(int status, Visit visit, @Nullable String email, @Nullable String problem) {
        String newAccount = register.isOpen() ? new Destination(visit.next()).after("/register") : null;
        String application = nameDestination.execute(visit.next()).orElse(null);
        return pages.showWithPasskeys(status, "Log in", new Login(visit, application, newAccount, email, problem));
    }

    private Response askForCode(int status, Visit visit, String mfaToken, @Nullable String problem) {
        return pages.show(status, "Enter your code", new LoginCode(visit, mfaToken, problem));
    }

    private Response askToConfirmEmail() {
        return pages.notice(403, "Confirm your e-mail",
                "We sent you a link when you registered. Open it, and then log in again.", CONFIRM_EMAIL);
    }
}
