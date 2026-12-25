package org.janus.modules.social.port.in.login;

import org.janus.modules.social.application.dto.login.SocialProviderDTO;

import java.util.List;
import java.util.UUID;

public interface IFindProvidersUseCase {

    /**
     * @return the systems with whose accounts people can log in here
     */
    List<SocialProviderDTO> all();

    /**
     * @return the ones where this user has an account that lets them in here
     */
    List<SocialProviderDTO> of(UUID userId);
}
