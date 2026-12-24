package org.janus.modules.oauth.application.service.connection;

import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import org.janus.modules.identity.port.in.user.IFindUserByIdUseCase;
import org.janus.modules.oauth.application.dto.connection.ConnectedApplicationDTO;
import org.janus.modules.oauth.port.in.connection.IAdministerConnectedApplicationsUseCase;
import org.janus.modules.oauth.port.in.connection.IManageConnectedApplicationsUseCase;
import org.janus.shared.domain.result.Result;
import org.janus.shared.domain.security.Caller;
import org.janus.shared.domain.security.OperatorLimits;
import org.janus.shared.infrastructure.persistence.tx.ResultTransaction;

import java.util.List;
import java.util.UUID;

@ApplicationScoped
@RequiredArgsConstructor
public class AdministerConnectedApplicationsUseCase implements IAdministerConnectedApplicationsUseCase {

    private final IFindUserByIdUseCase findUserById;
    private final OperatorLimits limits;
    private final IManageConnectedApplicationsUseCase applications;

    @Override
    public Result<List<ConnectedApplicationDTO>> find(UUID userId) {
        return findUserById.execute(userId).map(user -> applications.find(userId));
    }

    @Override
    @ResultTransaction
    public Result<Void> remove(UUID userId, UUID id, Caller operator) {
        return limits.checkUser(userId, operator).flatMap(allowed -> applications.remove(userId, id));
    }
}
