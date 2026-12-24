package org.janus.modules.oauth.application.dto.client;

import org.janus.modules.oauth.domain.client.ClientType;
import org.janus.modules.oauth.domain.client.GrantType;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Set;
import java.util.UUID;

public record OAuthClientDTO(
        UUID id,
        String clientId,
        String name,
        ClientType type,
        Set<GrantType> grantTypes,
        Set<String> scopes,
        List<String> audiences,
        Set<String> redirectUris,
        Set<String> postLogoutRedirectUris,
        String backchannelLogoutUri,
        String homePage,
        String privacyPolicy,
        String terms,
        Boolean requiresPkce,
        Boolean isTrusted,
        Boolean isActive,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt
) {
}
