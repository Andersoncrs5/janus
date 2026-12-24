package org.janus.modules.audit.adapter.in.web;

import jakarta.ws.rs.container.ContainerRequestContext;
import jakarta.ws.rs.container.ContainerResponseContext;
import jakarta.ws.rs.container.ContainerResponseFilter;
import jakarta.ws.rs.container.ResourceInfo;
import jakarta.ws.rs.ext.Provider;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.janus.modules.audit.domain.event.RequestRefused;
import org.janus.modules.audit.port.in.record.IRecordAuditUseCase;
import org.janus.shared.domain.client.Provenance;
import org.janus.shared.infrastructure.security.access.RequiresPermission;
import org.janus.shared.infrastructure.web.CurrentProvenance;
import org.janus.shared.infrastructure.web.Problem;

import java.util.Set;

/**
 * Records what a known user did not get, because they may not or because they tried too often. An answer that asks for
 * another login refuses nothing yet.
 */
@Slf4j
@Provider
@RequiredArgsConstructor
public class RefusalFilter implements ContainerResponseFilter {

    private static final Set<Integer> REFUSALS = Set.of(403, 429);

    private final ResourceInfo resource;
    private final CurrentProvenance currentProvenance;
    private final IRecordAuditUseCase recordAudit;

    @Override
    public void filter(ContainerRequestContext request, ContainerResponseContext response) {
        if (!REFUSALS.contains(response.getStatus())) {
            return;
        }
        Provenance provenance = currentProvenance.get();
        if (provenance.caller() == null) {
            return;
        }
        try {
            recordAudit.execute(refusalOf(request, response), provenance);
        } catch (RuntimeException e) {
            log.error("A refused request could not be recorded", e);
        }
    }

    private RequestRefused refusalOf(ContainerRequestContext request, ContainerResponseContext response) {
        RequiresPermission permission = resource.getResourceMethod().getAnnotation(RequiresPermission.class);
        return new RequestRefused(
                request.getMethod(),
                request.getUriInfo().getPath(),
                permission == null ? null : permission.value(),
                response.getEntity() instanceof Problem problem ? problem.code() : null);
    }
}
