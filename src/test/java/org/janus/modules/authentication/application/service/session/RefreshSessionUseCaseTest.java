package org.janus.modules.authentication.application.service.session;

import org.janus.modules.authentication.application.dto.auth.TokenResponse;
import org.janus.shared.domain.client.ClientInfo;
import org.janus.shared.domain.result.Result;
import org.janus.shared.domain.security.SecretTokens;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("RefreshSessionUseCase")
class RefreshSessionUseCaseTest {

    private static final ClientInfo CLIENT = new ClientInfo("10.0.0.7", "JUnit");
    private static final String HASH = SecretTokens.hash("token");

    @Mock
    RefreshTokenRotation rotation;

    @Mock
    ReusedRefreshTokens reused;

    @InjectMocks
    RefreshSessionUseCase useCase;

    @Test
    @DisplayName("gives the new tokens")
    void refreshes() {
        Result<TokenResponse> tokens =
                Result.ok(new TokenResponse("access", null, "refresh", null, null, List.of(), null));
        when(rotation.rotate(HASH, CLIENT)).thenReturn(tokens);

        assertThat(useCase.execute("token", CLIENT)).isSameAs(tokens);
        verifyNoInteractions(reused);
    }

    @Test
    @DisplayName("checks whether a token that it refuses was used before, once the refusal is over")
    void refuses() {
        Result<TokenResponse> refused = Result.unauthorized("refused");
        when(rotation.rotate(HASH, CLIENT)).thenReturn(refused);

        assertThat(useCase.execute("token", CLIENT)).isSameAs(refused);

        InOrder order = inOrder(rotation, reused);
        order.verify(rotation).rotate(HASH, CLIENT);
        order.verify(reused).check(HASH);
    }
}
