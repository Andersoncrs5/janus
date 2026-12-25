package org.janus.modules.oauth.domain.login;

import org.janus.modules.oauth.UserGrantSamples;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

@Tag("unit")
@DisplayName("UserGrant")
class UserGrantTest {

    @Test
    @DisplayName("goes on without the session only when the user let the application work without them")
    void offline() {
        assertThat(UserGrantSamples.grant().scopes(Set.of("openid")).build().isOffline()).isFalse();
        assertThat(UserGrantSamples.grant().scopes(Set.of("openid", "offline_access")).build().isOffline()).isTrue();
    }
}
