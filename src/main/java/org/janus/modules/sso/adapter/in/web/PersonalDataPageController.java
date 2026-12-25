package org.janus.modules.sso.adapter.in.web;

import io.quarkus.qute.CheckedTemplate;
import io.quarkus.qute.TemplateInstance;
import io.smallrye.common.annotation.RunOnVirtualThread;
import jakarta.annotation.Nullable;
import jakarta.annotation.security.PermitAll;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.HttpHeaders;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import lombok.RequiredArgsConstructor;
import org.janus.modules.authentication.application.dto.auth.OpenedSession;
import org.janus.modules.identity.application.dto.personal.PersonalDataDTO;
import org.janus.modules.identity.port.in.personal.IManagePersonalDataUseCase;
import org.janus.shared.domain.result.Result;
import org.janus.shared.domain.security.Caller;
import org.janus.shared.infrastructure.json.JsonCodec;
import org.janus.shared.infrastructure.web.page.FromOwnPages;
import org.janus.shared.infrastructure.web.page.Link;
import org.janus.shared.infrastructure.web.page.Pages;
import org.jboss.resteasy.reactive.RestForm;

import java.util.function.Function;

/**
 * Where users take a copy of their data, or ask to be forgotten.
 */
@Path("/account/data")
@Produces(MediaType.TEXT_HTML)
@RequiredArgsConstructor
public class PersonalDataPageController {

    private static final Destination PAGE = new Destination("/account/data");
    private static final String TITLE = "Your data";

    private final IManagePersonalDataUseCase personalData;
    private final CurrentBrowser browser;
    private final Pages pages;
    private final JsonCodec json;

    @CheckedTemplate(basePath = "sso", defaultName = CheckedTemplate.HYPHENATED_ELEMENT_NAME)
    record PersonalData(String email, @Nullable String problem) implements TemplateInstance {
    }

    @GET
    @RunOnVirtualThread
    @PermitAll
    public Response open() {
        return browser.session()
                .map(opened -> pages.show(200, TITLE, new PersonalData(opened.user().getEmail(), null)))
                .orElseGet(() -> pages.redirect(PAGE.after("/login")));
    }

    @POST
    @Path("/copy")
    @FromOwnPages
    @RunOnVirtualThread
    @PermitAll
    public Response copy() {
        return withRecentLogin(opened -> {
            Caller me = opened.toCaller();
            Result<PersonalDataDTO> copy = personalData.copy(me.userId(), me);
            return copy.isFailure() ? refuse(copy) : Response.ok(json.write(copy.getData()), MediaType.APPLICATION_JSON)
                    .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"janus-data.json\"")
                    .header(HttpHeaders.CACHE_CONTROL, "no-store")
                    .build();
        });
    }

    /**
     * @param sure that the user knows what it means
     */
    @POST
    @Path("/erase")
    @FromOwnPages
    @RunOnVirtualThread
    @PermitAll
    public Response erase(@RestForm @Nullable String sure) {
        return withRecentLogin(opened -> {
            Caller me = opened.toCaller();
            if (sure == null) {
                return pages.show(400, TITLE, new PersonalData(opened.user().getEmail(),
                        "Say that you know that there is no way back"));
            }
            Result<Void> erased = personalData.erase(me.userId(), me);
            return erased.isFailure() ? refuse(erased) : Response
                    .fromResponse(pages.notice(200, "You are forgotten",
                            "Your account does not exist anymore. Thank you for the time with us.", null))
                    .cookie(browser.end())
                    .build();
        });
    }

    private Response refuse(Result<?> result) {
        return pages.notice(result.getStatus(), "That did not work", Refusals.explain(result),
                new Link("Back to your data", PAGE.path()));
    }

    /**
     * Whoever finds an open browser must not leave with everything, or leave nothing behind.
     */
    private Response withRecentLogin(Function<OpenedSession, Response> action) {
        OpenedSession opened = browser.session().orElse(null);
        if (opened == null) {
            return pages.redirect(PAGE.after("/login"));
        }
        return browser.isRecent(opened) ? action.apply(opened) : pages.redirect(PAGE.after("/login/confirm"));
    }
}
