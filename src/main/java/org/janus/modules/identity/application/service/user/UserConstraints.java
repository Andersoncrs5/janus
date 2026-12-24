package org.janus.modules.identity.application.service.user;

import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.shared.domain.result.Result;

import java.util.Map;

/**
 * What to answer when a rule of the users table is broken.
 */
public final class UserConstraints {

    public static final Map<String, Result<UserEntity>> ERRORS = Map.of(
            "uk_users_active_email", Result.conflict("Email already exists"),
            "uk_users_active_username", Result.conflict("Username already exists"));

    private UserConstraints() {
    }
}
