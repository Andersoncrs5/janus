package org.janus.modules.oauth.port.in.connection;

import org.janus.modules.oauth.application.dto.connection.ConnectedApplicationDTO;
import org.janus.shared.domain.result.Result;
import org.janus.shared.domain.security.Caller;

import java.util.List;
import java.util.UUID;

/**
 * Lets operators look after the applications that may use the account of somebody else.
 */
public interface IAdministerConnectedApplicationsUseCase {

    Result<List<ConnectedApplicationDTO>> find(UUID userId);

    Result<Void> remove(UUID userId, UUID id, Caller operator);
}
