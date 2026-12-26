package org.janus.modules.oauth.adapter.out.login;

import io.netty.handler.codec.http.QueryStringDecoder;
import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.oauth.domain.entity.OAuthClientEntity;
import org.janus.modules.oauth.port.out.OAuthClientRepository;
import org.janus.modules.sso.port.out.DestinationNames;

import java.util.List;
import java.util.Optional;

/**
 * Tells the login page the name of the application that sent the user there.
 */
@ApplicationScoped
@RequiredArgsConstructor
public class ApplicationNames implements DestinationNames {

    private final OAuthClientRepository clients;

    @Override
    public Optional<String> nameOf(String path) {
        QueryStringDecoder address = new QueryStringDecoder(path);
        List<String> clientIds = address.parameters().getOrDefault("client_id", List.of());
        if (!address.path().equals("/oauth2/authorize") || clientIds.size() != 1 || clientIds.getFirst().isEmpty()) {
            return Optional.empty();
        }
        return clients.findByClientId(clientIds.getFirst())
                .filter(OAuthClientEntity::getIsActive)
                .filter(OAuthClientEntity::logsUsersIn)
                .map(OAuthClientEntity::getName);
    }
}
