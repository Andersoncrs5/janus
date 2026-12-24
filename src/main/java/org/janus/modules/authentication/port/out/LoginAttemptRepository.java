package org.janus.modules.authentication.port.out;

import org.janus.modules.authentication.domain.entity.LoginAttemptEntity;
import org.janus.shared.domain.base.GenericRepository;

import java.util.UUID;

public interface LoginAttemptRepository extends GenericRepository<LoginAttemptEntity, UUID> {
}
