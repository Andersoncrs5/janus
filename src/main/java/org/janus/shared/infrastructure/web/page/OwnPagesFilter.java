package org.janus.shared.infrastructure.web.page;

import jakarta.annotation.Priority;
import jakarta.ws.rs.Priorities;
import jakarta.ws.rs.container.ContainerRequestContext;
import jakarta.ws.rs.container.ContainerRequestFilter;
import jakarta.ws.rs.ext.Provider;
import lombok.RequiredArgsConstructor;
import org.janus.shared.infrastructure.web.Responses;

@Provider
@FromOwnPages
@Priority(Priorities.AUTHENTICATION)
@RequiredArgsConstructor
public class OwnPagesFilter implements ContainerRequestFilter {

    private final OwnPages ownPages;

    @Override
    public void filter(ContainerRequestContext request) {
        if (!ownPages.sent(request.getHeaderString("Sec-Fetch-Site"), request.getHeaderString("Origin"))) {
            request.abortWith(Responses.problem(403, "This did not come from a page of this site"));
        }
    }
}
