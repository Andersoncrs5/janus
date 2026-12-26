package org.janus.modules.social.adapter.out.provider;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.janus.modules.social.domain.profile.SocialProfile;
import org.janus.shared.infrastructure.json.JsonCodec;
import org.janus.support.FakeSite;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.Map;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;

@Tag("unit")
@DisplayName("DiscordAccounts")
class DiscordAccountsTest {

    private final FakeSite site = new FakeSite();
    private final DiscordAccounts accounts = new DiscordAccounts(
            site.address(), new ProviderHttp(FakeSite.http(), new JsonCodec(new ObjectMapper())));

    @AfterEach
    void stop() {
        site.close();
    }

    static Stream<Arguments> people() {
        return Stream.of(
                argumentSet("a name that everybody sees", Map.of("id", "1077", "username", "ana77",
                                "global_name", "Ana Souza", "email", "ana@example.org", "verified", true),
                        new SocialProfile("discord", "1077", "ana@example.org", true, "Ana Souza")),
                argumentSet("only a name for the login",
                        Map.of("id", "1077", "username", "ana77", "email", "ana@example.org", "verified", false),
                        new SocialProfile("discord", "1077", "ana@example.org", false, "ana77")),
                argumentSet("no e-mail, as who registered with a phone",
                        Map.of("id", "1077", "username", "ana77", "verified", false),
                        new SocialProfile("discord", "1077", null, false, "ana77")));
    }

    @ParameterizedTest
    @MethodSource("people")
    @DisplayName("tells who it is, for somebody with ")
    void people(Map<String, Object> user, SocialProfile expected) {
        site.answer("/users/@me", 200, user);

        assertThat(accounts.of("the token")).isEqualTo(expected);

        assertThat(site.received("/users/@me").getFirst().header("Authorization")).isEqualTo("Bearer the token");
    }
}
