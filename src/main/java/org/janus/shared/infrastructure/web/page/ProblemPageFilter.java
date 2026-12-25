package org.janus.shared.infrastructure.web.page;

import jakarta.ws.rs.container.ContainerRequestContext;
import jakarta.ws.rs.container.ContainerResponseContext;
import jakarta.ws.rs.container.ContainerResponseFilter;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.ext.Provider;
import lombok.RequiredArgsConstructor;
import org.janus.shared.infrastructure.web.Problem;

import java.lang.annotation.Annotation;

/**
 * Shows the errors as pages to people. A browser asks for HTML when somebody opens a page, and the programs that use
 * the API do not.
 */
@Provider
@RequiredArgsConstructor
public class ProblemPageFilter implements ContainerResponseFilter {

    private final Pages pages;

    @Override
    @SuppressWarnings("PMD.CloseResource") // The page is a text, and there is nothing to close
    public void filter(ContainerRequestContext request, ContainerResponseContext response) {
        if (response.getEntity() instanceof Problem problem && isPerson(request)) {
            Response page = pages.failure(problem);
            page.getHeaders().forEach((name, values) -> response.getHeaders().put(name, values));
            response.setEntity(page.getEntity(), new Annotation[0], page.getMediaType());
        }
    }

    private static boolean isPerson(ContainerRequestContext request) {
        return request.getAcceptableMediaTypes().stream()
                .anyMatch(type -> !type.isWildcardType() && type.isCompatible(MediaType.TEXT_HTML_TYPE));
    }
}
