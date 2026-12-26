package org.janus.modules.oauth.port.in.token;

import org.janus.shared.domain.result.Result;

import java.util.Map;

public interface IReadUserInfoUseCase {

    /**
     * @param accessToken of the user, that an application has
     * @return what the application may know about the user, with the names of OpenID Connect
     */
    Result<Map<String, Object>> execute(String accessToken);
}
