package org.janus.modules.authentication.port.in.auth;

import org.janus.modules.authentication.domain.session.AuthenticationMethod;

import java.util.Set;
import java.util.UUID;

public interface IFindAuthenticationMethodsUseCase {

    /**
     * @return the ways in which a user can prove who they are
     */
    Set<AuthenticationMethod> execute(UUID userId);
}
