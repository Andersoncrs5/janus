package com.example.notes;

import io.quarkus.oidc.IdToken;
import io.quarkus.qute.CheckedTemplate;
import io.quarkus.qute.TemplateInstance;
import io.quarkus.security.Authenticated;
import io.quarkus.security.identity.SecurityIdentity;
import jakarta.annotation.security.PermitAll;
import jakarta.annotation.security.RolesAllowed;
import jakarta.inject.Inject;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import org.eclipse.microprofile.jwt.JsonWebToken;
import org.jboss.resteasy.reactive.RestForm;

import java.net.URI;
import java.util.List;

/**
 * For people. Who is not logged in goes to Janus and comes back, before one of these methods runs.
 */
@Path("/")
@Produces(MediaType.TEXT_HTML)
public class NotesPage {

    static final String WRITE = "notes:write";
    private static final int LONGEST = 500;

    @Inject
    @IdToken
    JsonWebToken user;

    @Inject
    SecurityIdentity identity;

    @Inject
    Notes notes;

    @CheckedTemplate
    static class Templates {

        static native TemplateInstance notes(String name, boolean mayWrite, List<Note> notes);

        static native TemplateInstance bye();
    }

    @GET
    @Authenticated
    public TemplateInstance show() {
        String name = user.containsClaim("name") ? user.getClaim("name") : user.getSubject();
        return Templates.notes(name, identity.hasRole(WRITE), notes.of(user.getSubject()));
    }

    @POST
    @RolesAllowed(WRITE)
    public Response write(@RestForm String text) {
        if (text != null && !text.isBlank()) {
            notes.write(user.getSubject(), text.strip().substring(0, Math.min(text.strip().length(), LONGEST)));
        }
        return Response.seeOther(URI.create("/")).build();
    }

    /**
     * Where Janus sends the browser after a logout.
     */
    @GET
    @Path("bye")
    @PermitAll
    public TemplateInstance bye() {
        return Templates.bye();
    }
}
