package org.janus.modules.authentication.application.service.session;

import org.janus.modules.authentication.application.dto.auth.OpenedSession;
import org.janus.modules.authentication.application.dto.auth.TokenResponse;
import org.janus.modules.authentication.domain.entity.SessionEntity;
import org.janus.modules.identity.domain.entity.UserEntity;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("IssueTokensUseCase")
class IssueTokensUseCaseTest {

    @Mock
    SessionTokens tokens;
    @InjectMocks
    IssueTokensUseCase useCase;

    @Test
    @DisplayName("gives the tokens of the session that the user has just opened")
    void issues() {
        OpenedSession opened = new OpenedSession(SessionEntity.builder().build(), UserEntity.builder().build());
        TokenResponse issued = new TokenResponse("access", null, "refresh", null, null, List.of(), null);
        when(tokens.issue(opened.session(), opened.user())).thenReturn(issued);

        assertThat(useCase.execute(opened)).isSameAs(issued);
    }

    @Test
    @DisplayName("gives a new device what tells it apart at the next login")
    void newDevice() {
        OpenedSession opened =
                new OpenedSession(SessionEntity.builder().build(), UserEntity.builder().build(), "device-token");
        when(tokens.issue(opened.session(), opened.user()))
                .thenReturn(new TokenResponse("access", null, "refresh", null, null, List.of(), null));

        assertThat(useCase.execute(opened))
                .returns("access", TokenResponse::token)
                .returns("device-token", TokenResponse::deviceToken);
    }
}
