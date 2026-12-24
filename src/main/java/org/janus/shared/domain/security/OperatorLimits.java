package org.janus.shared.domain.security;

import org.janus.shared.domain.result.Result;

import java.util.UUID;

/**
 * Keeps operators from acting on somebody who can do more than them, which would be a way to get more than they have.
 */
public interface OperatorLimits {

    Result<Void> checkUser(UUID userId, UUID operatorId);
}
