package org.janus.modules.social.application.service.login;

import org.janus.modules.social.application.dto.login.SocialProviderDTO;
import org.janus.modules.social.domain.entity.SocialLoginEntity;
import org.janus.modules.social.port.out.SocialLoginRepository;
import org.janus.modules.social.port.out.SocialProvider;
import org.janus.modules.social.port.out.SocialProviders;
import org.janus.shared.infrastructure.properties.PublicAddress;
import org.janus.shared.infrastructure.properties.PublicAddressSamples;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
@DisplayName("FindProvidersUseCase")
class FindProvidersUseCaseTest {

    private static final UUID USER = UUID.randomUUID();

    @Mock
    SocialProviders providers;

    @Mock
    SocialLoginRepository logins;

    @Spy
    PublicAddress address = PublicAddressSamples.address("https://id.example.org");

    @InjectMocks
    FindProvidersUseCase useCase;

    private static SocialProviderDTO dto(String id, String name) {
        return new SocialProviderDTO(id, name, "https://id.example.org/login/with/" + id);
    }

    private static SocialProvider provider(String id, String name) {
        SocialProvider provider = mock(SocialProvider.class);
        when(provider.id()).thenReturn(id);
        lenient().when(provider.name()).thenReturn(name);
        return provider;
    }

    @BeforeEach
    void setUp() {
        List<SocialProvider> all = List.of(provider("google", "Google"), provider("x", "X"));
        when(providers.all()).thenReturn(all);
    }

    @Test
    @DisplayName("lists the providers that are on, in their order")
    void all() {
        assertThat(useCase.all())
                .containsExactly(dto("google", "Google"), dto("x", "X"));
    }

    @Test
    @DisplayName("knows with which ones a user can log in, but for the ones that are off")
    void ofUser() {
        when(logins.findByUserId(USER)).thenReturn(List.of(
                SocialLoginEntity.builder().provider("github").build(),
                SocialLoginEntity.builder().provider("x").build(),
                SocialLoginEntity.builder().provider("x").build()));

        assertThat(useCase.of(USER)).containsExactly(dto("x", "X"));
    }
}
