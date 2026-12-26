package org.janus.modules.sso.adapter.in.web;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;

@Tag("unit")
@DisplayName("Destination")
class DestinationTest {

    @ParameterizedTest
    @CsvSource(quoteCharacter = '"', value = {
            "/account, /account",
            "/oauth2/authorize?client_id=shop&state=a%26b, /oauth2/authorize?client_id=shop&state=a%26b",
            "/login?continue=%2Faccount, /login?continue=%2Faccount",
            "///evil.example, /evil.example",
            "/account#top, /account"})
    @DisplayName("is a page of this site")
    void ownPages(String asked, String path) {
        assertThat(Destination.of(asked).path()).isEqualTo(path);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {
            "https://evil.example/account", "//evil.example/account", "////evil.example", "/\\evil.example",
            "\\\\evil.example", "/\t/evil.example", "javascript:alert(1)", "data:text/html,hello", "account", "?a=b",
            "/a b", "/%"})
    @DisplayName("is the account of the user when it is anywhere else")
    void otherSites(String asked) {
        assertThat(Destination.of(asked).path()).isEqualTo("/account");
    }

    @Test
    @DisplayName("comes back in the link to the page that goes first")
    void after() {
        String link = Destination.of("/oauth2/authorize?client_id=shop&state=a%26b").after("/login");

        assertThat(link).isEqualTo("/login?continue=%2Foauth2%2Fauthorize%3Fclient_id%3Dshop%26state%3Da%2526b");
    }
}
