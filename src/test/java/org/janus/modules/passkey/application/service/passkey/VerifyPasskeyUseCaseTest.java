package org.janus.modules.passkey.application.service.passkey;

import org.janus.modules.passkey.application.dto.passkey.AuthenticationCredentialDTO;
import org.janus.modules.passkey.application.dto.passkey.CredentialDescriptorDTO;
import org.janus.modules.passkey.application.dto.passkey.RequestOptionsDTO;
import org.janus.modules.passkey.domain.ceremony.Ceremony;
import org.janus.modules.passkey.domain.ceremony.PasskeyUse;
import org.janus.modules.passkey.domain.entity.PasskeyEntity;
import org.janus.modules.passkey.port.out.PasskeyRepository;
import org.janus.modules.passkey.port.out.PasskeyVerifier;
import org.janus.shared.domain.result.Result;
import org.janus.shared.infrastructure.properties.PasskeyProperties;
import org.janus.shared.infrastructure.properties.TokenProperties;
import org.janus.support.ConfigMappings;
import org.janus.support.TestClock;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("VerifyPasskeyUseCase")
class VerifyPasskeyUseCaseTest {

    private static final UUID USER = UUID.fromString("00112233-4455-6677-8899-aabbccddeeff");
    private static final OffsetDateTime NOW = OffsetDateTime.ofInstant(TestClock.START, ZoneOffset.UTC);
    private static final PasskeyUse USE = new PasskeyUse(8, true);
    private static final PasskeyEntity PASSKEY = PasskeyEntity.builder()
            .id(UUID.randomUUID())
            .userId(USER)
            .credentialId("credential")
            .transports(Set.of("usb"))
            .build();
    private static final AuthenticationCredentialDTO CREDENTIAL = credential("ABEiM0RVZneImaq7zN3u_w");

    @Mock
    PasskeyRepository repository;

    @Mock
    PasskeyChallenges challenges;

    @Mock
    PasskeyVerifier verifier;

    @Spy
    PasskeyOptions options = new PasskeyOptions(
            new RelyingParty(ConfigMappings.of(PasskeyProperties.class, Map.of()), ConfigMappings.of(
                    TokenProperties.class, Map.of("janus.security.token.issuer", "https://id.janus.org"))),
            ConfigMappings.of(PasskeyProperties.class, Map.of()));

    @Spy
    Clock clock = new TestClock();

    @InjectMocks
    VerifyPasskeyUseCase useCase;

    private static AuthenticationCredentialDTO credential(String userHandle) {
        return new AuthenticationCredentialDTO("credential",
                new AuthenticationCredentialDTO.Response("client data", "authenticator data", "signature", userHandle));
    }

    @BeforeEach
    void setUp() {
        lenient().when(challenges.take(eq(Ceremony.AUTHENTICATION), any(), eq("client data")))
                .thenReturn(Optional.of("challenge"));
        lenient().when(repository.findByCredentialId("credential")).thenReturn(Optional.of(PASSKEY));
        lenient().when(verifier.verifyAuthentication("challenge", PASSKEY, CREDENTIAL.response()))
                .thenReturn(Optional.of(USE));
        lenient().when(repository.recordUse(PASSKEY.getId(), USE, NOW)).thenReturn(true);
    }

    @Test
    @DisplayName("lets anybody answer, without saying who has a passkey")
    void optionsForAnybody() {
        when(challenges.create(Ceremony.AUTHENTICATION, null)).thenReturn("challenge");

        assertThat(useCase.options(null))
                .isEqualTo(new RequestOptionsDTO("challenge", 300_000, "id.janus.org", List.of(), "required"));

        verifyNoInteractions(repository);
    }

    @Test
    @DisplayName("asks a user for one of theirs")
    void optionsForOne() {
        when(challenges.create(Ceremony.AUTHENTICATION, USER)).thenReturn("challenge");
        when(repository.findByUserId(USER)).thenReturn(List.of(PASSKEY));

        assertThat(useCase.options(USER).allowCredentials())
                .containsExactly(new CredentialDescriptorDTO("public-key", "credential", Set.of("usb")));
    }

    @Test
    @DisplayName("tells whose the passkey is, and records its use")
    void recognizes() {
        assertThat(useCase.execute(null, CREDENTIAL)).returns(200, Result::getStatus).returns(USER, Result::getData);

        InOrder order = inOrder(challenges, repository, verifier);
        order.verify(challenges).take(Ceremony.AUTHENTICATION, null, "client data");
        order.verify(repository).findByCredentialId("credential");
        order.verify(verifier).verifyAuthentication("challenge", PASSKEY, CREDENTIAL.response());
        order.verify(repository).recordUse(PASSKEY.getId(), USE, NOW);
    }

    private void assertRefused(String code, UUID userId, AuthenticationCredentialDTO credential) {
        assertThat(useCase.execute(userId, credential))
                .returns(403, Result::getStatus)
                .returns(code, Result::getCode);
    }

    @Test
    @DisplayName("does not accept the same answer twice, nor one that took too long")
    void usedChallenge() {
        when(challenges.take(Ceremony.AUTHENTICATION, null, "client data")).thenReturn(Optional.empty());

        assertRefused("invalid_challenge", null, CREDENTIAL);

        verifyNoInteractions(repository, verifier);
    }

    @Test
    @DisplayName("does not know a passkey that was removed, even in the meantime")
    void removed() {
        when(repository.recordUse(PASSKEY.getId(), USE, NOW)).thenReturn(false);
        assertRefused("unknown_passkey", null, CREDENTIAL);

        when(repository.findByCredentialId("credential")).thenReturn(Optional.empty());
        assertRefused("unknown_passkey", null, CREDENTIAL);
    }

    @Test
    @DisplayName("does not let a user answer with the passkey of another")
    void ofAnotherUser() {
        assertThat(useCase.execute(USER, CREDENTIAL).isSuccess()).isTrue();
        assertRefused("unknown_passkey", UUID.randomUUID(), CREDENTIAL);
        assertRefused("invalid_passkey", null, credential("AAAAAAAAAAAAAAAAAAAAAA"));

        verify(verifier, times(1)).verifyAuthentication(any(), any(), any());
    }

    @Test
    @DisplayName("lets the authenticator leave out whose the passkey is, but only when it was asked for one of a user")
    void withoutUserHandle() {
        AuthenticationCredentialDTO credential = credential(null);
        when(verifier.verifyAuthentication("challenge", PASSKEY, credential.response())).thenReturn(Optional.of(USE));

        assertThat(useCase.execute(USER, credential).getData()).isEqualTo(USER);
        assertRefused("invalid_passkey", null, credential);
    }

    @Test
    @DisplayName("does not record the use of an answer that it cannot trust")
    void untrusted() {
        when(verifier.verifyAuthentication("challenge", PASSKEY, CREDENTIAL.response())).thenReturn(Optional.empty());

        assertRefused("invalid_passkey", null, CREDENTIAL);

        verify(repository, never()).recordUse(any(), any(), any());
    }
}
