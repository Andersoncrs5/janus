package org.janus.modules.oauth.port.in.client;

import org.janus.modules.oauth.application.dto.client.OAuthClientFilterDTO;
import org.janus.modules.oauth.application.dto.client.OAuthClientSettingsDTO;
import org.janus.modules.oauth.domain.entity.OAuthClientEntity;
import org.janus.shared.domain.page.Page;
import org.janus.shared.domain.result.Result;
import org.janus.shared.domain.security.Caller;

import java.util.UUID;

public interface IManageOAuthClientsUseCase {

    Page<OAuthClientEntity> find(OAuthClientFilterDTO filter);

    Result<OAuthClientEntity> findById(UUID id);

    /**
     * Replaces all the settings. Who the application is, and whether it has a server, stays the same.
     */
    Result<OAuthClientEntity> update(UUID id, OAuthClientSettingsDTO settings, Caller operator);

    Result<Void> delete(UUID id, Caller operator);
}
