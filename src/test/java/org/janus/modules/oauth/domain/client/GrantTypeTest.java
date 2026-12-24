package org.janus.modules.oauth.domain.client;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("GrantType")
class GrantTypeTest {

    @Test
    @DisplayName("has the names of the standard, and no other is one")
    void parse() {
        assertThat(GrantType.parse("authorization_code")).contains(GrantType.AUTHORIZATION_CODE);
        assertThat(GrantType.parse("refresh_token")).contains(GrantType.REFRESH_TOKEN);
        assertThat(GrantType.parse("client_credentials")).contains(GrantType.CLIENT_CREDENTIALS);
        assertThat(GrantType.parse("CLIENT_CREDENTIALS")).isEmpty();
        assertThat(GrantType.parse("password")).isEmpty();
    }
}
