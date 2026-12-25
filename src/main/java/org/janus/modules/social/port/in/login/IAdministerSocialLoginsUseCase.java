package org.janus.modules.social.port.in.login;

import org.janus.modules.social.domain.entity.SocialLoginEntity;
import org.janus.shared.domain.result.Result;
import org.janus.shared.domain.security.Caller;

import java.util.List;
import java.util.UUID;

/**
 * What operators do with the logins that users have at other systems.
 */
public interface IAdministerSocialLoginsUseCase {

    Result<List<SocialLoginEntity>> find(UUID userId);

    Result<Void> remove(UUID userId, UUID id, Caller operator);
}
