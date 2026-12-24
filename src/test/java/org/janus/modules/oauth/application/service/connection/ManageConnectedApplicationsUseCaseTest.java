package org.janus.modules.oauth.application.service.connection;

import org.janus.modules.oauth.port.out.UserGrantRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.UUID;

import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
@DisplayName("ManageConnectedApplicationsUseCase")
class ManageConnectedApplicationsUseCaseTest {

    private static final UUID USER = UUID.randomUUID();

    @Mock
    UserGrantRepository grants;

    @InjectMocks
    ManageConnectedApplicationsUseCase useCase;

    @Test
    @DisplayName("ends what every application got from the user")
    void endsAll() {
        useCase.endAll(USER);

        verify(grants).revokeAllByUserId(USER);
    }
}
