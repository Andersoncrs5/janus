package org.janus.modules.oauth.port.out;

import org.janus.modules.oauth.domain.login.AuthorizationCode;
import org.janus.modules.oauth.domain.login.UsedCode;

import java.util.Optional;

public interface AuthorizationCodeRepository {

    void insert(String codeHash, AuthorizationCode code);

    /**
     * Records that somebody showed a code. Two that do it at the same time get different numbers.
     */
    Optional<UsedCode> use(String codeHash);
}
