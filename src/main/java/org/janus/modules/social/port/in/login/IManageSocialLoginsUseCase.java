package org.janus.modules.social.port.in.login;

import org.janus.modules.social.domain.entity.SocialLoginEntity;
import org.janus.modules.social.domain.profile.SocialProfile;
import org.janus.shared.domain.result.Result;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface IManageSocialLoginsUseCase {

    List<SocialLoginEntity> find(UUID userId);

    /**
     * Lets the user log in with the account at the provider.
     */
    Result<SocialLoginEntity> add(UUID userId, SocialProfile profile);

    /**
     * @return the user who logs in like this, and uses it now
     */
    Optional<UUID> recognize(SocialProfile profile);

    Result<Void> remove(UUID userId, UUID id);

    void removeAll(UUID userId);
}
