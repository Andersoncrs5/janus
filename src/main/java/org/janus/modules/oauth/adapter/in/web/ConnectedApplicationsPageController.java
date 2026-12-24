package org.janus.modules.oauth.adapter.in.web;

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
import org.janus.modules.authorization.domain.entity.PermissionEntity;
import org.janus.modules.authorization.port.in.permission.IFindActivePermissionsUseCase;
import org.janus.modules.oauth.application.dto.connection.ConnectedApplicationDTO;
import org.janus.modules.oauth.domain.scope.OidcScope;
import org.janus.modules.oauth.port.in.connection.IManageConnectedApplicationsUseCase;
import org.janus.shared.infrastructure.web.page.FromOwnPages;
import org.janus.shared.infrastructure.web.page.Pages;
import org.jboss.resteasy.reactive.RestForm;

import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Path("/account/applications")
@Produces(MediaType.TEXT_HTML)
@RequiredArgsConstructor
public class ConnectedApplicationsPageController {

    private static final String PAGE = "/account/applications";
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("d MMMM uuuu", Locale.ENGLISH);

    private final IManageConnectedApplicationsUseCase manageApplications;
    private final IFindActivePermissionsUseCase findPermissions;
    private final BrowserLogin login;
    private final Pages pages;

    @CheckedTemplate(basePath = "oauth", defaultName = CheckedTemplate.HYPHENATED_ELEMENT_NAME)
    record Applications(List<Connection> connections) implements TemplateInstance {
    }

    /**
     * @param allowedOn  {@code null} when nobody asked the user
     * @param lastUsedOn {@code null} when the application has nothing now
     */
    record Connection(
            ConnectedApplicationDTO application,
            List<OidcScope> scopes,
            List<PermissionEntity> permissions,
            @Nullable String allowedOn,
            @Nullable String lastUsedOn
    ) {
    }

    @GET
    @RunOnVirtualThread
    @PermitAll
    public Response open() {
        OpenedSession opened = login.session();
        if (opened == null) {
            return logIn();
        }
        List<Connection> connections = manageApplications.find(opened.user().getId()).stream()
                .map(this::describe)
                .toList();
        return pages.show(200, "Applications that use your account", new Applications(connections));
    }

    private Connection describe(ConnectedApplicationDTO application) {
        return new Connection(
                application,
                OidcScope.in(application.scopes()),
                findPermissions.find(OidcScope.permissionsIn(application.scopes())),
                dayOf(application.allowedAt()),
                dayOf(application.lastUsedAt()));
    }

    @Nullable
    private static String dayOf(@Nullable OffsetDateTime date) {
        return date == null ? null : DAY.format(date);
    }

    /**
     * An application that is gone already leads to the same page.
     */
    @POST
    @FromOwnPages
    @RunOnVirtualThread
    @PermitAll
    public Response remove(@RestForm @NotNull UUID id) {
        OpenedSession opened = login.session();
        if (opened == null) {
            return logIn();
        }
        manageApplications.remove(opened.user().getId(), id);
        return pages.redirect(PAGE);
    }

    private Response logIn() {
        return pages.redirect("/login?continue=" + PAGE);
    }
}
