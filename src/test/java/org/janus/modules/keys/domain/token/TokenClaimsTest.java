package org.janus.modules.keys.domain.token;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

@Tag("unit")
@DisplayName("TokenClaims")
class TokenClaimsTest {

    @Test
    @DisplayName("reads who a token is for, written in any of the two ways")
    void audiences() {
        assertThat(TokenClaims.audiencesOf(Map.of("aud", "crm"))).containsExactly("crm");
        assertThat(TokenClaims.audiencesOf(Map.of("aud", List.of("crm", "billing"))))
                .containsExactlyInAnyOrder("crm", "billing");
    }

    @Test
    @DisplayName("reads what a token is for, which may be nothing")
    void scopes() {
        assertThat(TokenClaims.scopesOf(Map.of("scope", "openid users:read")))
                .containsExactlyInAnyOrder("openid", "users:read");
        assertThat(TokenClaims.scopesOf(Map.of())).isEmpty();
    }
}
