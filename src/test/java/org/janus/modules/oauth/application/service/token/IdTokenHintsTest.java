package org.janus.modules.oauth.application.service.token;

import org.janus.modules.keys.domain.token.TokenType;
import org.janus.modules.keys.port.in.token.ISignTokensUseCase;
import org.janus.modules.oauth.application.dto.token.IdTokenHint;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("IdTokenHints")
class IdTokenHintsTest {

    private static final UUID USER = UUID.randomUUID();
    private static final UUID SESSION = UUID.randomUUID();

    @Mock
    ISignTokensUseCase tokenSigner;

    @InjectMocks
    IdTokenHints hints;

    static Stream<Arguments> tokens() {
        return Stream.of(
                argumentSet("the login of a user",
                        Map.of("sub", USER.toString(), "aud", "shop", "sid", SESSION.toString()),
                        new IdTokenHint("shop", USER, SESSION)),
                argumentSet("a user whose login was forgotten long ago",
                        Map.of("sub", USER.toString(), "aud", List.of("shop")),
                        new IdTokenHint("shop", USER, null)));
    }

    @ParameterizedTest
    @MethodSource("tokens")
    @DisplayName("say which application got it, and who it is about")
    void reads(Map<String, Object> claims, IdTokenHint hint) {
        when(tokenSigner.recognize(TokenType.ID, "token")).thenReturn(Optional.of(claims));

        assertThat(hints.read("token")).contains(hint);
    }

    @Test
    @DisplayName("say nothing when Janus did not write the token")
    void foreign() {
        when(tokenSigner.recognize(TokenType.ID, "token")).thenReturn(Optional.empty());

        assertThat(hints.read("token")).isEmpty();
    }
}
