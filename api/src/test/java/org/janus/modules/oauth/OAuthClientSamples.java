package org.janus.modules.oauth;

import org.janus.modules.oauth.domain.client.ClientType;
import org.janus.modules.oauth.domain.client.GrantType;
import org.janus.modules.oauth.domain.entity.OAuthClientEntity;

import java.util.Set;
import java.util.UUID;

import static org.janus.modules.oauth.OAuthClientSamples.mobileApp;
import static org.janus.modules.oauth.OAuthClientSamples.service;
import static org.janus.modules.oauth.OAuthClientSamples.webApp;

/**
 * Applications for the tests.
 */
public final class OAuthClientSamples {

    private OAuthClientSamples() {
    }

    /**
     * An application with a server, which logs users in.
     */
    public static OAuthClientEntity.OAuthClientEntityBuilder<?, ?> webApp() {
        return OAuthClientEntity.builder()
                .clientId("web-" + UUID.randomUUID())
                .name("Web app")
                .type(ClientType.CONFIDENTIAL)
                .grantTypes(Set.of(GrantType.AUTHORIZATION_CODE, GrantType.REFRESH_TOKEN))
                .redirectUris(Set.of("https://app.example.com/callback"))
                .scopes(Set.of("openid", "profile", "email"));
    }

    /**
     * An application on the phone of the user.
     */
    public static OAuthClientEntity.OAuthClientEntityBuilder<?, ?> mobileApp() {
        return webApp()
                .clientId("mobile-" + UUID.randomUUID())
                .name("Mobile app")
                .type(ClientType.PUBLIC)
                .redirectUris(Set.of("com.example.app:/callback"));
    }

    /**
     * A program that acts for itself.
     */
    public static OAuthClientEntity.OAuthClientEntityBuilder<?, ?> service(String... scopes) {
        return OAuthClientEntity.builder()
                .clientId("service-" + UUID.randomUUID())
                .name("Service")
                .type(ClientType.CONFIDENTIAL)
                .grantTypes(Set.of(GrantType.CLIENT_CREDENTIALS))
                .scopes(Set.of(scopes));
    }
}
