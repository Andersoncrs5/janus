package org.janus.modules.oauth.adapter.out.login;

import org.janus.modules.oauth.OAuthClientSamples;
import org.janus.modules.oauth.domain.entity.OAuthClientEntity;
import org.janus.modules.oauth.port.out.OAuthClientRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("ApplicationNames")
class ApplicationNamesTest {

    @Mock
    OAuthClientRepository clients;

    @InjectMocks
    ApplicationNames names;

    @Test
    @DisplayName("gives the name of the application that wants the login")
    void name() {
        when(clients.findByClientId("my shop"))
                .thenReturn(Optional.of(OAuthClientSamples.webApp().name("Shop").build()));

        assertThat(names.nameOf("/oauth2/authorize?scope=openid&client_id=my%20shop")).contains("Shop");
    }

    static Stream<OAuthClientEntity> useless() {
        return Stream.of(OAuthClientSamples.webApp().isActive(false).build(), OAuthClientSamples.service().build());
    }

    @ParameterizedTest
    @MethodSource("useless")
    @DisplayName("says nothing about an application that logs nobody in")
    void useless(OAuthClientEntity client) {
        when(clients.findByClientId("shop")).thenReturn(Optional.of(client));

        assertThat(names.nameOf("/oauth2/authorize?client_id=shop")).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {"/account?client_id=shop", "/oauth2/authorize", "/oauth2/authorize?client_id",
            "/oauth2/authorize?client_id=shop&client_id=bank", "/oauth2/authorizes?client_id=shop"})
    @DisplayName("knows nothing about other pages, nor about one that names nobody")
    void others(String path) {
        assertThat(names.nameOf(path)).isEmpty();

        verifyNoInteractions(clients);
    }
}
