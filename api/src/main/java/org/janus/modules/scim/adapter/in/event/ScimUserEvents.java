package org.janus.modules.scim.adapter.in.event;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;
import lombok.RequiredArgsConstructor;
import org.janus.modules.identity.domain.event.UserDeleted;
import org.janus.modules.scim.port.in.IManageResourcesUseCase;

@ApplicationScoped
@RequiredArgsConstructor
public class ScimUserEvents {

    private final IManageResourcesUseCase resources;

    void forget(@Observes UserDeleted event) {
        resources.forget(event.userId());
    }
}
