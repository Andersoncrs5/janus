package org.janus.modules.authentication.port.in.auth;

import org.janus.modules.authentication.application.dto.auth.LoginOutcome;
import org.janus.modules.social.domain.profile.SocialProfile;
import org.janus.shared.domain.client.ClientInfo;
import org.janus.shared.domain.result.Result;

public interface ILoginWithProviderUseCase {

    /**
     * Logs in who logged in at another system, and creates an account for who has none.
     *
     * @param profile what that system says about the person
     */
    Result<LoginOutcome> execute(SocialProfile profile, ClientInfo client);
}
