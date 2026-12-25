package org.janus.modules.scim.adapter.in.web;

import jakarta.ws.rs.container.ContainerRequestContext;
import jakarta.ws.rs.container.ContainerResponseContext;
import jakarta.ws.rs.container.ContainerResponseFilter;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.ext.Provider;
import org.janus.shared.infrastructure.web.Problem;

import java.lang.annotation.Annotation;

/**
 * Says what went wrong in the words of the protocol, wherever Janus noticed it.
 */
@Provider
public class ScimErrorFilter implements ContainerResponseFilter {

    private static final MediaType JSON = MediaType.valueOf(Scim.JSON);

    @Override
    public void filter(ContainerRequestContext request, ContainerResponseContext response) {
        if (response.getEntity() instanceof Problem problem
                && request.getUriInfo().getPath().startsWith(Scim.PATH)) {
            response.setEntity(ScimError.of(problem), new Annotation[0], JSON);
        }
    }
}
