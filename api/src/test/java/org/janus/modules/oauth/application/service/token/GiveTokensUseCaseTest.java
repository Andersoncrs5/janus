package org.janus.modules.oauth.application.service.token;

import org.janus.modules.oauth.application.dto.client.AuthenticatedClient;
import org.janus.modules.oauth.application.dto.token.OAuthTokens;
import org.janus.modules.oauth.application.dto.token.TokenRequest;
import org.janus.modules.oauth.domain.client.GrantType;
import org.janus.shared.domain.result.Result;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.janus.modules.oauth.OAuthClientSamples.service;
import static org.janus.modules.oauth.OAuthClientSamples.webApp;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("GiveTokensUseCase")
class GiveTokensUseCaseTest {

    private static final AuthenticatedClient SERVICE = new AuthenticatedClient(service().build(), UUID.randomUUID());

    @Mock
    TokenGrant grant;

    private GiveTokensUseCase useCase;

    @BeforeEach
    void setUp() {
        lenient().when(grant.type()).thenReturn(GrantType.CLIENT_CREDENTIALS);
        useCase = new GiveTokensUseCase(List.of(grant));
    }

    private static TokenRequest request(String grantType) {
        return TokenRequest.builder().grantType(grantType).build();
    }

    @Test
    @DisplayName("gives tokens in the way that the application asks for")
    void gives() {
        TokenRequest request = request("client_credentials");
        OAuthTokens tokens = OAuthTokens.builder().accessToken("token").build();
        when(grant.give(SERVICE, request)).thenReturn(Result.ok(tokens));

        assertThat(useCase.execute(SERVICE, request).getData()).isSameAs(tokens);
    }

    @Test
    @DisplayName("knows the ways to get tokens that there are")
    void grantTypes() {
        assertThat(useCase.grantTypes()).containsExactly(GrantType.CLIENT_CREDENTIALS);
    }

    @ParameterizedTest
    @CsvSource(nullValues = "-", value = {
            "-,                  invalid_request",
            "password,           unsupported_grant_type",
            "refresh_token,      unsupported_grant_type",
            "client_credentials, unauthorized_client",
    })
    @DisplayName("says what is wrong with the way that the application asks for")
    void wrongGrant(String grantType, String code) {
        assertThat(useCase.execute(new AuthenticatedClient(webApp().build(), null), request(grantType)))
                .returns(400, Result::getStatus)
                .returns(code, Result::getCode);

        verify(grant, never()).give(any(), any());
    }
}
