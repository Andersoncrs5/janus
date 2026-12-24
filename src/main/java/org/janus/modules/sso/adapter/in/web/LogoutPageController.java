package org.janus.modules.sso.adapter.in.web;

import io.quarkus.qute.CheckedTemplate;
import io.quarkus.qute.TemplateInstance;
import io.smallrye.common.annotation.RunOnVirtualThread;
import jakarta.annotation.security.PermitAll;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import lombok.RequiredArgsConstructor;
import org.janus.shared.infrastructure.web.page.FromOwnPages;
import org.janus.shared.infrastructure.web.page.Link;
import org.janus.shared.infrastructure.web.page.Pages;

/**
 * Where people log out, which takes a click: a link of another site must not be enough.
 */
@Path("/logout")
@Produces(MediaType.TEXT_HTML)
@RequiredArgsConstructor
public class LogoutPageController {

    private final CurrentBrowser browser;
    private final Pages pages;

    @CheckedTemplate(basePath = "sso", defaultName = CheckedTemplate.HYPHENATED_ELEMENT_NAME)
    record Logout(String email) implements TemplateInstance {
    }

    @GET
    @RunOnVirtualThread
    @PermitAll
    public Response open() {
        return browser.session()
                .map(opened -> pages.show(200, "Log out?", new Logout(opened.user().getEmail())))
                .orElseGet(this::loggedOut);
    }

    @POST
    @FromOwnPages
    @RunOnVirtualThread
    @PermitAll
    public Response logOut() {
        browser.session();
        return Response.fromResponse(loggedOut()).cookie(browser.end()).build();
    }

    private Response loggedOut() {
        return pages.notice(200, "You are logged out", "Come back soon.", new Link("Log in", "/login"));
    }
}
