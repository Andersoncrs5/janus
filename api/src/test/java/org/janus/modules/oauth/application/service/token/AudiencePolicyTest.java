package org.janus.modules.oauth.application.service.token;

import org.janus.modules.oauth.domain.entity.OAuthClientEntity;
import org.janus.shared.domain.result.Result;
import org.janus.shared.infrastructure.properties.TokenProperties;
import org.janus.support.ConfigMappings;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.janus.modules.oauth.OAuthClientSamples.service;

@Tag("unit")
@DisplayName("AudiencePolicy")
class AudiencePolicyTest {

    private static final OAuthClientEntity CLIENT = service().audiences(List.of("billing", "https://crm.org")).build();

    private final AudiencePolicy policy = new AudiencePolicy(
            ConfigMappings.of(TokenProperties.class, Map.of("janus.security.token.issuer", "https://id.janus.org")));

    @Test
    @DisplayName("lets an application choose who the token is for, among who it may talk to")
    void chooses() {
        assertThat(policy.audienceOf(CLIENT, "https://crm.org").getData()).isEqualTo("https://crm.org");
        assertThat(policy.audienceOf(CLIENT, "https://other.org"))
                .returns(400, Result::getStatus)
                .returns("invalid_target", Result::getCode);
    }

    @Test
    @DisplayName("takes the first one, or Janus itself, when the application does not choose")
    void defaults() {
        assertThat(policy.audienceOf(CLIENT, null).getData()).isEqualTo("billing");
        assertThat(policy.audienceOf(service().build(), null).getData()).isEqualTo("https://id.janus.org");
    }

    @Test
    @DisplayName("holds an application to what it said when the user logged in")
    void granted() {
        assertThat(policy.audienceOf(CLIENT, null, null).getData()).isEqualTo("billing");
        assertThat(policy.audienceOf(CLIENT, null, "https://crm.org").getData()).isEqualTo("https://crm.org");
        assertThat(policy.audienceOf(CLIENT, "https://crm.org", null).getData()).isEqualTo("https://crm.org");
        assertThat(policy.audienceOf(CLIENT, "https://crm.org", "https://crm.org").getData())
                .isEqualTo("https://crm.org");
        assertThat(policy.audienceOf(CLIENT, "https://crm.org", "billing").getCode()).isEqualTo("invalid_target");
    }

    @Test
    @DisplayName("knows whether an application may still talk to who a token is for")
    void stillAllowed() {
        assertThat(policy.allows(CLIENT, Set.of("billing"))).isTrue();
        assertThat(policy.allows(CLIENT, Set.of("https://crm.org", "https://id.janus.org"))).isTrue();
        assertThat(policy.allows(CLIENT, Set.of("billing", "bank"))).isFalse();
    }
}
