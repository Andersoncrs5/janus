package org.janus.modules.social.adapter.out.provider;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.janus.modules.social.domain.profile.ProviderException;
import org.janus.modules.social.domain.profile.SocialProfile;
import org.janus.shared.infrastructure.json.JsonCodec;
import org.janus.support.FakeSite;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@Tag("unit")
@DisplayName("XAccounts")
class XAccountsTest {

    private final FakeSite site = new FakeSite();
    private final XAccounts accounts = new XAccounts(
            site.address(), new ProviderHttp(FakeSite.http(), new JsonCodec(new ObjectMapper())));

    @AfterEach
    void stop() {
        site.close();
    }

    @Test
    @DisplayName("tells who it is, with the e-mail that the person confirmed")
    void profile() {
        site.answer("/2/users/me", 200, Map.of("data", Map.of(
                "id", "1077", "name", "Ana Souza", "username", "ana77", "confirmed_email", "ana@example.org")));

        assertThat(accounts.of("the token"))
                .isEqualTo(new SocialProfile("x", "1077", "ana@example.org", true, "Ana Souza"));

        FakeSite.Received request = site.received("/2/users/me").getFirst();
        assertThat(request.header("Authorization")).isEqualTo("Bearer the token");
        assertThat(request.query()).isEqualTo(Map.of("user.fields", "confirmed_email"));
    }

    @Test
    @DisplayName("goes without an e-mail when the person has none there")
    void withoutEmail() {
        site.answer("/2/users/me", 200, Map.of("data", Map.of("id", "1077", "name", "Ana Souza")));

        assertThat(accounts.of("the token"))
                .isEqualTo(new SocialProfile("x", "1077", null, false, "Ana Souza"));
    }

    @Test
    @DisplayName("sees that X did not say who it is")
    void nobody() {
        site.answer("/2/users/me", 200, Map.of("errors", List.of(Map.of("title", "Not Found"))));

        assertThatThrownBy(() -> accounts.of("the token")).isInstanceOfSatisfying(ProviderException.class,
                problem -> assertThat(problem.getKind()).isEqualTo(ProviderException.Kind.REFUSED));
    }
}
