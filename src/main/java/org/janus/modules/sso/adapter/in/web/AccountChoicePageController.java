package org.janus.modules.sso.adapter.in.web;

import io.quarkus.qute.CheckedTemplate;
import io.quarkus.qute.TemplateInstance;
import io.smallrye.common.annotation.RunOnVirtualThread;
import jakarta.annotation.Nullable;
import jakarta.annotation.security.PermitAll;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import lombok.RequiredArgsConstructor;
import org.janus.modules.sso.port.in.session.INameDestinationUseCase;
import org.janus.shared.infrastructure.web.page.Pages;
import org.jboss.resteasy.reactive.RestQuery;

/**
 * Asks who goes on, when an application wants the user to choose.
 */
@Path("/login/account")
@Produces(MediaType.TEXT_HTML)
@RequiredArgsConstructor
public class AccountChoicePageController {

    private final INameDestinationUseCase nameDestination;
    private final CurrentBrowser browser;
    private final Pages pages;

    /**
     * @param next        where the user goes after this
     * @param application who that is, if it is not Janus
     * @param another     where somebody else logs in
     */
    @CheckedTemplate(basePath = "sso", defaultName = CheckedTemplate.HYPHENATED_ELEMENT_NAME)
    record AccountChoice(String email, String next, @Nullable String application, String another)
            implements TemplateInstance {
    }

    @GET
    @RunOnVirtualThread
    @PermitAll
    public Response open(@RestQuery("continue") String next) {
        Destination destination = Destination.of(next);
        return browser.session()
                .map(opened -> pages.show(200, "Choose an account", new AccountChoice(
                        opened.user().getEmail(),
                        destination.path(),
                        nameDestination.execute(destination.path()).orElse(null),
                        destination.after("/login?switch=true"))))
                .orElseGet(() -> pages.redirect(destination.after("/login")));
    }
}
