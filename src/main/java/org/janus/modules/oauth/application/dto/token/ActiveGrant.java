package org.janus.modules.oauth.application.dto.token;

import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.modules.oauth.domain.entity.OAuthClientEntity;
import org.janus.modules.oauth.domain.login.UserGrant;

/**
 * What an application got from a user, when all of them are still good.
 */
public record ActiveGrant(UserGrant grant, OAuthClientEntity client, UserEntity user) {
}
