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
@DisplayName("GitHubAccounts")
class GitHubAccountsTest {

    private final FakeSite site = new FakeSite();
    private final GitHubAccounts accounts = new GitHubAccounts(
            site.address(), new ProviderHttp(FakeSite.http(), new JsonCodec(new ObjectMapper())));

    @AfterEach
    void stop() {
        site.close();
    }

    private static Map<String, Object> email(String address, boolean primary, boolean verified) {
        return Map.of("email", address, "primary", primary, "verified", verified);
    }

    @Test
    @DisplayName("tells who it is, with the first e-mail of the account")
    void profile() {
        site.answer("/user", 200, Map.of(
                        "id", 1077, "login", "ana77", "name", "Ana Souza", "email", "public@example.org"))
                .answer("/user/emails", 200, List.of(
                        email("old@example.org", false, true), email("ana@example.org", true, true)));

        assertThat(accounts.of("the token"))
                .isEqualTo(new SocialProfile("github", "1077", "ana@example.org", true, "Ana Souza"));

        assertThat(site.received("/user").getFirst().header("Authorization")).isEqualTo("Bearer the token");
        assertThat(site.received("/user/emails").getFirst().header("Authorization")).isEqualTo("Bearer the token");
    }

    @Test
    @DisplayName("tells when the e-mail is not verified")
    void unverified() {
        site.answer("/user", 200, Map.of("id", 1077, "login", "ana77"))
                .answer("/user/emails", 200, List.of(email("ana@example.org", true, false)));

        assertThat(accounts.of("the token"))
                .isEqualTo(new SocialProfile("github", "1077", "ana@example.org", false, "ana77"));
    }

    @Test
    @DisplayName("goes without an e-mail when the application at GitHub may not see it")
    void notAllowed() {
        site.answer("/user", 200, Map.of("id", 1077, "login", "ana77")).answer("/user/emails", 403, Map.of());
        assertThat(accounts.of("the token").email()).isNull();

        site.answer("/user/emails", 200, List.of("something else"));
        assertThat(accounts.of("the token").email()).isNull();
    }

    @Test
    @DisplayName("does not go on when GitHub has a problem")
    void unavailable() {
        site.answer("/user", 200, Map.of("id", 1077, "login", "ana77")).answer("/user/emails", 500, "");

        assertThatThrownBy(() -> accounts.of("the token")).isInstanceOf(ProviderException.class);
    }
}
