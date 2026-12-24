package org.janus.modules.passkey.application.service.passkey;

import org.janus.modules.identity.domain.entity.UserEntity;
import org.janus.modules.identity.port.in.user.IFindUserByIdUseCase;
import org.janus.modules.passkey.application.dto.passkey.AddPasskeyDTO;
import org.janus.modules.passkey.application.dto.passkey.CreationOptionsDTO;
import org.janus.modules.passkey.application.dto.passkey.CredentialDescriptorDTO;
import org.janus.modules.passkey.application.dto.passkey.RegistrationCredentialDTO;
import org.janus.modules.passkey.domain.ceremony.Ceremony;
import org.janus.modules.passkey.domain.entity.PasskeyEntity;
import org.janus.modules.passkey.port.out.PasskeyRepository;
import org.janus.modules.passkey.port.out.PasskeyVerifier;
import org.janus.shared.domain.exception.DataIntegrityViolationException.Kind;
import org.janus.shared.domain.result.Result;
import org.janus.shared.infrastructure.properties.PasskeyProperties;
import org.janus.shared.infrastructure.properties.TokenProperties;
import org.janus.support.ConfigMappings;
import org.janus.support.SoftwareAuthenticator;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.janus.support.Violations.violationOf;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;
import static org.mockito.AdditionalAnswers.returnsFirstArg;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("AddPasskeyUseCase")
class AddPasskeyUseCaseTest {

    private static final UserEntity USER = UserEntity.builder()
            .id(UUID.fromString("00112233-4455-6677-8899-aabbccddeeff"))
            .email("user@janus.org")
            .fullName("Janus User")
            .build();
    private static final RegistrationCredentialDTO.Response RESPONSE =
            new RegistrationCredentialDTO.Response("client data", "attestation", Set.of("usb"));

    @Mock
    PasskeyRepository repository;

    @Mock
    PasskeyChallenges challenges;

    @Mock
    PasskeyVerifier verifier;

    @Mock
    IFindUserByIdUseCase findUserById;

    @Spy
    PasskeyProperties properties =
            ConfigMappings.of(PasskeyProperties.class, Map.of("janus.security.passkey.max-per-user", "2"));

    @Spy
    PasskeyOptions options = new PasskeyOptions(
            new RelyingParty(ConfigMappings.of(PasskeyProperties.class, Map.of()), ConfigMappings.of(
                    TokenProperties.class, Map.of("janus.security.token.issuer", "https://id.janus.org"))),
            ConfigMappings.of(PasskeyProperties.class, Map.of()));

    @Spy
    AuthenticatorNames names = new AuthenticatorNames();

    @InjectMocks
    AddPasskeyUseCase useCase;

    @Captor
    ArgumentCaptor<PasskeyEntity> stored;

    private static PasskeyEntity passkey(String credentialId) {
        return PasskeyEntity.builder()
                .credentialId(credentialId)
                .aaguid(SoftwareAuthenticator.AAGUID)
                .transports(Set.of("usb"))
                .build();
    }

    private Result<PasskeyEntity> add(String name) {
        return useCase.add(USER.getId(), new AddPasskeyDTO(name, new RegistrationCredentialDTO(RESPONSE)));
    }

    @Test
    @DisplayName("asks the browser for a passkey that recognizes the user and needs no e-mail to log in")
    void asks() {
        when(repository.findByUserId(USER.getId())).thenReturn(List.of(passkey("existing")));
        when(findUserById.execute(USER.getId())).thenReturn(Result.ok(USER));
        when(challenges.create(Ceremony.REGISTRATION, USER.getId())).thenReturn("challenge");

        assertThat(useCase.options(USER.getId()).getData()).isEqualTo(new CreationOptionsDTO(
                new CreationOptionsDTO.Party("id.janus.org", "Janus"),
                new CreationOptionsDTO.User("ABEiM0RVZneImaq7zN3u_w", "user@janus.org", "Janus User"),
                "challenge",
                List.of(new CreationOptionsDTO.Algorithm("public-key", -8),
                        new CreationOptionsDTO.Algorithm("public-key", -7),
                        new CreationOptionsDTO.Algorithm("public-key", -257)),
                300_000,
                List.of(new CredentialDescriptorDTO("public-key", "existing", Set.of("usb"))),
                new CreationOptionsDTO.Selection("required", true, "required"),
                "none"));
    }

    @Test
    @DisplayName("shows the e-mail of who did not say a name")
    void namelessUser() {
        UserEntity nameless = UserEntity.builder().id(USER.getId()).email("user@janus.org").build();
        when(findUserById.execute(USER.getId())).thenReturn(Result.ok(nameless));

        assertThat(useCase.options(USER.getId()).getData().user().displayName()).isEqualTo("user@janus.org");
    }

    static Stream<Arguments> names() {
        return Stream.of(
                argumentSet("the one that the user chose", " Work laptop ", "Work laptop"),
                argumentSet("the one of who keeps it", null, "Google Password Manager"));
    }

    @ParameterizedTest
    @MethodSource("names")
    @DisplayName("stores a passkey that it can trust, with a name")
    void adds(String given, String name) {
        when(challenges.take(Ceremony.REGISTRATION, USER.getId(), "client data")).thenReturn(Optional.of("challenge"));
        when(verifier.verifyRegistration("challenge", RESPONSE)).thenReturn(Optional.of(passkey("new")));
        when(repository.insert(any())).then(returnsFirstArg());

        Result<PasskeyEntity> result = add(given);

        verify(repository).insert(stored.capture());
        assertThat(stored.getValue())
                .returns(USER.getId(), PasskeyEntity::getUserId)
                .returns("new", PasskeyEntity::getCredentialId)
                .returns(name, PasskeyEntity::getName);
        assertThat(result).returns(201, Result::getStatus).returns(stored.getValue(), Result::getData);
    }

    @Test
    @DisplayName("does not accept the same answer twice, nor one that took too long")
    void usedChallenge() {
        when(challenges.take(Ceremony.REGISTRATION, USER.getId(), "client data")).thenReturn(Optional.empty());

        assertThat(add("key")).returns(400, Result::getStatus).returns("invalid_challenge", Result::getCode);

        verifyNoInteractions(verifier);
        verify(repository, never()).insert(any());
    }

    @Test
    @DisplayName("stores nothing that it cannot trust")
    void untrusted() {
        when(challenges.take(Ceremony.REGISTRATION, USER.getId(), "client data")).thenReturn(Optional.of("challenge"));
        when(verifier.verifyRegistration("challenge", RESPONSE)).thenReturn(Optional.empty());

        assertThat(add("key")).returns(400, Result::getStatus).returns("invalid_passkey", Result::getCode);

        verify(repository, never()).insert(any());
    }

    @Test
    @DisplayName("does not add the passkey of somebody else")
    void existing() {
        when(challenges.take(Ceremony.REGISTRATION, USER.getId(), "client data")).thenReturn(Optional.of("challenge"));
        when(verifier.verifyRegistration("challenge", RESPONSE)).thenReturn(Optional.of(passkey("new")));
        when(repository.insert(any())).thenThrow(violationOf(Kind.UNIQUE, "uk_passkeys_credential_id"));

        assertThat(add("key")).returns(409, Result::getStatus).returns("passkey_exists", Result::getCode);
    }

    @Test
    @DisplayName("lets each user have a limited number of them")
    void tooMany() {
        when(repository.findByUserId(USER.getId())).thenReturn(List.of(passkey("a"), passkey("b")));

        assertThat(useCase.options(USER.getId())).returns(409, Result::getStatus)
                .returns("too_many_passkeys", Result::getCode);
        assertThat(add("key")).returns(409, Result::getStatus).returns("too_many_passkeys", Result::getCode);

        verifyNoInteractions(challenges, verifier);
    }
}
