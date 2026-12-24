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
import org.janus.modules.authentication.application.dto.auth.OpenedSession;
import org.janus.modules.authentication.application.dto.session.StepUpDTO;
import org.janus.modules.authentication.port.in.session.IStepUpUseCase;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.modules.mfa.port.in.factor.IVerifySecondFactorUseCase;
import org.janus.modules.passkey.application.dto.passkey.AuthenticationCredentialDTO;
import org.janus.modules.passkey.port.in.passkey.IManagePasskeysUseCase;
import org.janus.modules.sso.port.in.session.INameDestinationUseCase;
import org.janus.shared.domain.result.Result;
import org.janus.shared.infrastructure.web.CurrentClient;
import org.janus.shared.infrastructure.web.Responses;
import org.janus.shared.infrastructure.web.page.FromOwnPages;
import org.janus.shared.infrastructure.web.page.Pages;
import org.jboss.resteasy.reactive.RestForm;
import org.jboss.resteasy.reactive.RestQuery;

/**
 * Asks who is logged in to prove again who they are, when an application or a page wants a recent login.
 */
@Path("/login/confirm")
@Produces(MediaType.TEXT_HTML)
@RequiredArgsConstructor
public class ConfirmIdentityPageController {

    private final IStepUpUseCase stepUp;
    private final IVerifySecondFactorUseCase secondFactor;
    private final IManagePasskeysUseCase passkeys;
    private final INameDestinationUseCase nameDestination;
    private final CurrentBrowser browser;
    private final CurrentClient client;
    private final Pages pages;

    /**
     * @param next        where the user goes after this
     * @param application who that is, if it is not Janus
     * @param another     where somebody else logs in
     * @param needsCode   whether the user has a second factor
     * @param hasPasskey  whether the user may use a passkey and not the password
     */
    @CheckedTemplate(basePath = "sso", defaultName = CheckedTemplate.HYPHENATED_ELEMENT_NAME)
    record ConfirmIdentity(
            String next,
            @Nullable String application,
            String another,
            String email,
            boolean needsCode,
            boolean hasPasskey,
            @Nullable String problem
    ) implements TemplateInstance {
    }

    @GET
    @RunOnVirtualThread
    @PermitAll
    public Response open(@RestQuery("continue") String next) {
        Destination destination = Destination.of(next);
        return browser.session()
                .map(opened -> ask(200, opened.user(), destination, null))
                .orElseGet(() -> logIn(destination));
    }

    @POST
    @FromOwnPages
    @RunOnVirtualThread
    @PermitAll
    public Response withPassword(
            @RestForm("continue") String next,
            @RestForm @NotBlank @Size(max = 128) String password,
            @RestForm @Size(max = 40) String code
    ) {
        Destination destination = Destination.of(next);
        OpenedSession opened = browser.session().orElse(null);
        if (opened == null) {
            return logIn(destination);
        }
        Result<?> result = stepUp.withPassword(
                opened.user().getId(), opened.session().getId(), new StepUpDTO(password, code), client.info());
        return result.isSuccess()
                ? Response.fromResponse(pages.goOn("Thank you", destination.path()))
                        .cookie(browser.renew(opened)).build()
                : ask(result.getStatus(), opened.user(), destination, result.getError());
    }

    @POST
    @Path("/passkey/options")
    @Consumes(MediaType.APPLICATION_JSON)
    @Produces(MediaType.APPLICATION_JSON)
    @FromOwnPages
    @RunOnVirtualThread
    @PermitAll
    public Response passkeyOptions() {
        return browser.session()
                .map(opened -> stepUp.passkeyOptions(opened.user().getId()))
                .map(options -> Responses.of(Result.ok(options), "Give the options to the browser!"))
                .orElseGet(ConfirmIdentityPageController::notLoggedIn);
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
    public Response withPasskey(@NotNull @Valid AuthenticationCredentialDTO credential) {
        OpenedSession opened = browser.session().orElse(null);
        if (opened == null) {
            return notLoggedIn();
        }
        Result<?> result = stepUp.withPasskey(opened.user().getId(), opened.session().getId(), credential);
        return result.isSuccess()
                ? Response.noContent().cookie(browser.renew(opened)).build()
                : Responses.of(result, null);
    }

    private Response ask(int status, UserEntity user, Destination destination, @Nullable String problem) {
        String title = "Confirm that it is you";
        boolean hasPasskey = !passkeys.find(user.getId()).passkeys().isEmpty();
        ConfirmIdentity content = new ConfirmIdentity(
                destination.path(),
                nameDestination.execute(destination.path()).orElse(null),
                destination.after("/login?switch=true"),
                user.getEmail(),
                secondFactor.isEnabled(user.getId()),
                hasPasskey,
                problem);
        return hasPasskey ? pages.showWithPasskeys(status, title, content) : pages.show(status, title, content);
    }

    private Response logIn(Destination destination) {
        return pages.redirect(destination.after("/login"));
    }

    private static Response notLoggedIn() {
        return Responses.problem(401, "Log in first");
    }
}
