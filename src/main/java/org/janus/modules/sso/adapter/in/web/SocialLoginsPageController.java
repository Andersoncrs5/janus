package org.janus.modules.sso.adapter.in.web;

import io.quarkus.qute.CheckedTemplate;
import io.quarkus.qute.TemplateInstance;
import io.smallrye.common.annotation.RunOnVirtualThread;
import jakarta.annotation.Nullable;
import jakarta.annotation.security.PermitAll;
import jakarta.validation.constraints.NotNull;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import lombok.RequiredArgsConstructor;
import org.janus.modules.authentication.application.dto.auth.OpenedSession;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.modules.social.application.dto.login.SocialProviderDTO;
import org.janus.modules.social.domain.visit.Errand;
import org.janus.modules.social.port.in.login.IFindProvidersUseCase;
import org.janus.modules.social.port.in.login.IManageSocialLoginsUseCase;
import org.janus.shared.domain.result.Result;
import org.janus.shared.infrastructure.limits.StrictlyLimited;
import org.janus.shared.infrastructure.web.page.Days;
import org.janus.shared.infrastructure.web.page.FromOwnPages;
import org.janus.shared.infrastructure.web.page.Link;
import org.janus.shared.infrastructure.web.page.Pages;
import org.jboss.resteasy.reactive.RestForm;
import org.jboss.resteasy.reactive.RestPath;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Where users see with which accounts at other systems they log in, add one or remove it.
 */
@Path("/account/logins")
@Produces(MediaType.TEXT_HTML)
@RequiredArgsConstructor
public class SocialLoginsPageController {

    static final Destination PAGE = new Destination("/account/logins");
    static final Link BACK = new Link("Back to your logins", PAGE.path());

    private final IManageSocialLoginsUseCase socialLogins;
    private final IFindProvidersUseCase findProviders;
    private final ProviderVisits visits;
    private final CurrentBrowser browser;
    private final Pages pages;

    @CheckedTemplate(basePath = "sso", defaultName = CheckedTemplate.HYPHENATED_ELEMENT_NAME)
    record SocialLogins(List<Login> logins, List<SocialProviderDTO> providers) implements TemplateInstance {
    }

    /**
     * @param account    how the user knows it, such as its e-mail
     * @param lastUsedOn {@code null} when nobody logged in with it yet
     */
    record Login(UUID id, String provider, String account, String addedOn, @Nullable String lastUsedOn) {
    }

    @GET
    @RunOnVirtualThread
    @PermitAll
    public Response open() {
        OpenedSession opened = browser.session().orElse(null);
        if (opened == null) {
            return pages.redirect(PAGE.after("/login"));
        }
        List<SocialProviderDTO> providers = findProviders.all();
        Map<String, String> names = providers.stream()
                .collect(Collectors.toMap(SocialProviderDTO::id, SocialProviderDTO::name));
        List<Login> logins = socialLogins.find(opened.user().getId()).stream()
                .map(login -> new Login(
                        login.getId(),
                        names.getOrDefault(login.getProvider(), login.getProvider()),
                        login.getLabel(),
                        Days.write(login.getCreatedAt()),
                        Days.write(login.getLastUsedAt())))
                .toList();
        return pages.show(200, "Logins at other systems", new SocialLogins(logins, providers));
    }

    @POST
    @Path("/{provider}")
    @FromOwnPages
    @RunOnVirtualThread
    @PermitAll
    @StrictlyLimited
    public Response add(@RestPath String provider) {
        return withRecentLogin(user ->
                visits.leave(provider, new Errand(PAGE.path(), false, user.getId()), true, BACK));
    }

    @POST
    @FromOwnPages
    @RunOnVirtualThread
    @PermitAll
    public Response remove(@RestForm @NotNull UUID id) {
        return withRecentLogin(user -> {
            Result<Void> removed = socialLogins.remove(user.getId(), id);
            return removed.isSuccess() ? pages.redirect(PAGE.path()) : visits.refuse(removed, BACK);
        });
    }

    /**
     * Whoever finds an open browser must not leave themself a way to get in later.
     */
    private Response withRecentLogin(Function<UserEntity, Response> change) {
        OpenedSession opened = browser.session().orElse(null);
        if (opened == null) {
            return pages.redirect(PAGE.after("/login"));
        }
        return browser.isRecent(opened)
                ? change.apply(opened.user())
                : pages.redirect(PAGE.after("/login/confirm"));
    }
}
