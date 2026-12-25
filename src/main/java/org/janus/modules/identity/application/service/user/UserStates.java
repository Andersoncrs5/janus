package org.janus.modules.identity.application.service.user;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.inject.Produces;
import jakarta.inject.Singleton;
import org.janus.modules.identity.application.mapper.UserMapper;
import org.janus.modules.identity.port.out.UserRepository;
import org.janus.shared.domain.event.StateSource;
import org.janus.shared.infrastructure.properties.EventProperties;

@ApplicationScoped
public class UserStates {

    @Produces
    @Singleton
    StateSource users(UserRepository repository, UserMapper mapper, EventProperties properties) {
        return StateSource.of("user", id -> repository.findById(id).map(mapper::toDTO).map(user -> {
            if (!properties.personalData()) {
                user.setEmail(null);
                user.setUsername(null);
                user.setFullName(null);
            }
            return user;
        }), repository::findIdsAfter);
    }
}
