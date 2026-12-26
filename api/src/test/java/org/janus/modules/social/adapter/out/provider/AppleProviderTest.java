package org.janus.modules.social.adapter.out.provider;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.janus.modules.social.domain.profile.SocialProfile;
import org.janus.modules.social.domain.visit.ProviderAnswer;
import org.janus.modules.social.domain.visit.ProviderRequest;
import org.janus.shared.infrastructure.json.JsonCodec;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.net.URI;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("AppleProvider")
class AppleProviderTest {

    private static final ProviderRequest REQUEST = new ProviderRequest("state", "nonce", "verifier", "callback");

    @Mock
    OidcProvider openId;

    @Spy
    JsonCodec json = new JsonCodec(new ObjectMapper());

    @InjectMocks
    AppleProvider provider;

    static Stream<Arguments> names() {
        return Stream.of(
                argumentSet("with both names", """
                        {"name": {"firstName": "Ana", "lastName": "Souza"}, "email": "evil@example.org"}""",
                        "Ana Souza"),
                argumentSet("with one name", "{\"name\": {\"firstName\": \"Ana\", \"lastName\": null}}", "Ana"),
                argumentSet("without a name", "{}", null),
                argumentSet("with something else", "{\"name\": \"Ana\"}", null),
                argumentSet("that is no JSON", "Ana", null),
                argumentSet("that is not there, as after the first time", null, null));
    }

    @ParameterizedTest
    @MethodSource("names")
    @DisplayName("takes only the name from the form of the browser: one ")
    void names(String user, String expected) {
        ProviderAnswer answer = new ProviderAnswer("state", "code", null, user);
        when(openId.profileOf(answer, REQUEST))
                .thenReturn(new SocialProfile("apple", "7", "ana@example.org", true, null));

        assertThat(provider.profileOf(answer, REQUEST))
                .isEqualTo(new SocialProfile("apple", "7", "ana@example.org", true, expected));
    }

    @Test
    @DisplayName("is an OpenID provider in everything else")
    void theRest() {
        when(openId.id()).thenReturn("apple");
        when(openId.name()).thenReturn("Apple");
        when(openId.loginAddress(REQUEST)).thenReturn(URI.create("https://appleid.apple.com/auth"));

        assertThat(provider.id()).isEqualTo("apple");
        assertThat(provider.name()).isEqualTo("Apple");
        assertThat(provider.loginAddress(REQUEST)).isEqualTo(URI.create("https://appleid.apple.com/auth"));
    }
}
