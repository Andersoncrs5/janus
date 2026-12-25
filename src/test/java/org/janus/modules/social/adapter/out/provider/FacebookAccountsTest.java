package org.janus.modules.social.adapter.out.provider;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.janus.modules.social.domain.profile.SocialProfile;
import org.janus.shared.infrastructure.json.JsonCodec;
import org.janus.support.FakeSite;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

@Tag("unit")
@DisplayName("FacebookAccounts")
class FacebookAccountsTest {

    private final FakeSite site = new FakeSite();
    private final FacebookAccounts accounts = new FacebookAccounts(
            site.address(), "the secret", new ProviderHttp(FakeSite.http(), new JsonCodec(new ObjectMapper())));

    @AfterEach
    void stop() {
        site.close();
    }

    @Test
    @DisplayName("tells who it is, with an e-mail that Facebook does not say that it checked")
    void profile() {
        site.answer("/me", 200, Map.of("id", "1077", "name", "Ana Souza", "email", "ana@example.org"));

        assertThat(accounts.of("the token"))
                .isEqualTo(new SocialProfile("facebook", "1077", "ana@example.org", false, "Ana Souza"));
    }

    @Test
    @DisplayName("proves that it is the application who asks")
    void proof() {
        site.answer("/me", 200, Map.of("id", "1077"));

        assertThat(accounts.of("the token").email()).isNull();

        FakeSite.Received request = site.received("/me").getFirst();
        assertThat(request.header("Authorization")).isEqualTo("Bearer the token");
        // printf 'the token' | openssl dgst -sha256 -hmac 'the secret'
        assertThat(request.query()).isEqualTo(Map.of(
                "fields", "id,name,email",
                "appsecret_proof", "f100d04d9f1a7f3fad059a5fcbbb23e7a45f6447eca26c153fb026e162441794"));
    }
}
