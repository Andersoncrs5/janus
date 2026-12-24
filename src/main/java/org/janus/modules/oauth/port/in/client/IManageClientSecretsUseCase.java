package org.janus.modules.oauth.port.in.client;

import org.janus.modules.oauth.application.dto.client.CreateClientSecretDTO;
import org.janus.modules.oauth.application.dto.client.NewClientSecretDTO;
import org.janus.modules.oauth.domain.entity.ClientSecretEntity;
import org.janus.shared.domain.result.Result;
import org.janus.shared.domain.security.Caller;

import java.util.List;
import java.util.UUID;

/**
 * Changes the secret of an application without stopping it: add another one, let the application use it, and then take the
 * old one away.
 */
public interface IManageClientSecretsUseCase {

    /**
     * @return the secrets that nobody took away, the newest first
     */
    Result<List<ClientSecretEntity>> find(UUID clientId);

    /**
     * @return the new secret, which nobody sees again
     */
    Result<NewClientSecretDTO> add(UUID clientId, CreateClientSecretDTO dto, Caller operator);

    Result<Void> remove(UUID clientId, UUID secretId, Caller operator);
}
