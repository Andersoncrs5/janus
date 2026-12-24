package org.janus.modules.oauth.application.service.connection;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.janus.modules.oauth.port.in.connection.IManageConnectedApplicationsUseCase;
import org.janus.modules.oauth.port.out.UserGrantRepository;

import java.util.UUID;

@ApplicationScoped
@RequiredArgsConstructor
public class ManageConnectedApplicationsUseCase implements IManageConnectedApplicationsUseCase {

    private final UserGrantRepository grants;

    @Override
    @Transactional
    public void endAll(UUID userId) {
        grants.revokeAllByUserId(userId);
    }
}
