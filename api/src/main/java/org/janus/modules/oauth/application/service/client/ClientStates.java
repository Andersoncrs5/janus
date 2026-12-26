package org.janus.modules.oauth.application.service.client;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.inject.Produces;
import jakarta.inject.Singleton;
import org.janus.modules.oauth.application.mapper.OAuthClientMapper;
import org.janus.modules.oauth.port.out.OAuthClientRepository;
import org.janus.shared.domain.event.StateSource;

@ApplicationScoped
public class ClientStates {

    @Produces
    @Singleton
    StateSource clients(OAuthClientRepository repository, OAuthClientMapper mapper) {
        return StateSource.of("oauth-client", id -> repository.findById(id).map(mapper::toDTO),
                repository::findIdsAfter);
    }
}
