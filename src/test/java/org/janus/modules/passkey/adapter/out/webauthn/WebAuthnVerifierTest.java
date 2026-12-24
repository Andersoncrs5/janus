package org.janus.modules.passkey.adapter.out.webauthn;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.janus.modules.passkey.application.dto.passkey.AuthenticationCredentialDTO;
import org.janus.modules.passkey.application.dto.passkey.RegistrationCredentialDTO;
import org.janus.modules.passkey.application.service.passkey.RelyingParty;
import org.janus.modules.passkey.domain.ceremony.PasskeyUse;
import org.janus.modules.passkey.domain.entity.PasskeyEntity;
import org.janus.shared.domain.security.SecretTokens;
import org.janus.shared.infrastructure.properties.PasskeyProperties;
import org.janus.shared.infrastructure.properties.TokenProperties;
import org.janus.support.ConfigMappings;
import org.janus.support.SoftwareAuthenticator;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;

@DisplayName("WebAuthnVerifier")
class WebAuthnVerifierTest {

    private static final String ORIGIN = "https://id.janus.org";
    private static final String CHALLENGE = SecretTokens.generate();
    private static final ObjectMapper JSON =
            new ObjectMapper().configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);

    private final WebAuthnVerifier verifier = new WebAuthnVerifier(new RelyingParty(
            ConfigMappings.of(PasskeyProperties.class, Map.of()),
            ConfigMappings.of(TokenProperties.class, Map.of("janus.security.token.issuer", ORIGIN))));

    private static Map<String, Object> options(String challenge, String relyingPartyId) {
        return Map.of(
                "challenge", challenge,
                "rpId", relyingPartyId,
                "rp", Map.of("id", relyingPartyId),
                "user", Map.of("id", "user"));
    }

    private static RegistrationCredentialDTO.Response registration(Map<String, Object> credential) {
        return JSON.convertValue(credential, RegistrationCredentialDTO.class).response();
    }

    private static AuthenticationCredentialDTO.Response authentication(Map<String, Object> credential) {
        return JSON.convertValue(credential, AuthenticationCredentialDTO.class).response();
    }

    private Optional<PasskeyEntity> register(SoftwareAuthenticator authenticator) {
        return verifier.verifyRegistration(
                CHALLENGE, registration(authenticator.create(options(CHALLENGE, "id.janus.org"))));
    }

    private Optional<PasskeyUse> use(PasskeyEntity passkey, SoftwareAuthenticator authenticator) {
        return verifier.verifyAuthentication(
                CHALLENGE, passkey, authentication(authenticator.get(options(CHALLENGE, "id.janus.org"))));
    }

    @Test
    @DisplayName("reads a new passkey, which syncs between the devices of its user")
    void synced() {
        SoftwareAuthenticator authenticator = new SoftwareAuthenticator(ORIGIN);

        assertThat(register(authenticator)).hasValueSatisfying(passkey -> assertThat(passkey)
                .returns(authenticator.credentialId(), PasskeyEntity::getCredentialId)
                .returns(SoftwareAuthenticator.AAGUID, PasskeyEntity::getAaguid)
                .returns(Set.of("internal", "hybrid"), PasskeyEntity::getTransports)
                .returns(true, PasskeyEntity::isBackupEligible)
                .returns(true, PasskeyEntity::isBackedUp)
                .returns(0L, PasskeyEntity::getSignCount));
    }

    @Test
    @DisplayName("reads a new passkey of a hardware key, which never leaves it")
    void hardware() {
        assertThat(register(new SoftwareAuthenticator(ORIGIN).hardware(6))).hasValueSatisfying(passkey ->
                assertThat(passkey)
                        .returns(false, PasskeyEntity::isBackupEligible)
                        .returns(false, PasskeyEntity::isBackedUp)
                        .returns(7L, PasskeyEntity::getSignCount));
    }

    static Stream<Arguments> untrustedRegistrations() {
        SoftwareAuthenticator good = new SoftwareAuthenticator(ORIGIN);
        return Stream.of(
                argumentSet("another challenge", good.create(options(SecretTokens.generate(), "id.janus.org"))),
                argumentSet("another site", new SoftwareAuthenticator("https://id.janus.org.evil.com")
                        .create(options(CHALLENGE, "id.janus.org"))),
                argumentSet("another relying party", good.create(options(CHALLENGE, "evil.com"))),
                argumentSet("nobody verified the user", new SoftwareAuthenticator(ORIGIN).withoutUserVerification()
                        .create(options(CHALLENGE, "id.janus.org"))),
                argumentSet("the answer of a login", with(good.create(options(CHALLENGE, "id.janus.org")),
                        "clientDataJSON", clientDataOf(good.get(options(CHALLENGE, "id.janus.org"))))),
                argumentSet("no attestation", with(good.create(options(CHALLENGE, "id.janus.org")),
                        "attestationObject", "bm90IGNib3I")),
                argumentSet("no base64", with(good.create(options(CHALLENGE, "id.janus.org")),
                        "attestationObject", "%%%")));
    }

    private static String clientDataOf(Map<String, Object> credential) {
        return (String) ((Map<?, ?>) credential.get("response")).get("clientDataJSON");
    }

    private static Map<String, Object> with(Map<String, Object> credential, String field, String value) {
        Map<Object, Object> response = new HashMap<>((Map<?, ?>) credential.get("response"));
        response.put(field, value);
        Map<String, Object> changed = new HashMap<>(credential);
        changed.put("response", response);
        return changed;
    }

    @ParameterizedTest
    @MethodSource("untrustedRegistrations")
    @DisplayName("refuses a new passkey that it cannot trust")
    void untrustedRegistration(Map<String, Object> credential) {
        assertThat(verifier.verifyRegistration(CHALLENGE, registration(credential))).isEmpty();
    }

    @Test
    @DisplayName("accepts who has the key, and tells what changed in it")
    void authenticates() {
        SoftwareAuthenticator synced = new SoftwareAuthenticator(ORIGIN);
        assertThat(use(register(synced).orElseThrow(), synced)).contains(new PasskeyUse(0, true));

        SoftwareAuthenticator hardware = new SoftwareAuthenticator(ORIGIN).hardware(6);
        assertThat(use(register(hardware).orElseThrow(), hardware)).contains(new PasskeyUse(8, false));
    }

    @Test
    @DisplayName("refuses a hardware key whose count went back, because somebody may have copied it")
    void clonedKey() {
        SoftwareAuthenticator authenticator = new SoftwareAuthenticator(ORIGIN).hardware(6);
        PasskeyEntity passkey = register(authenticator).orElseThrow();

        assertThat(use(passkey, authenticator.hardware(6))).isEmpty();
    }

    @Test
    @DisplayName("refuses an answer that it cannot trust")
    void untrustedAuthentication() {
        SoftwareAuthenticator authenticator = new SoftwareAuthenticator(ORIGIN);
        PasskeyEntity passkey = register(authenticator).orElseThrow();
        Map<String, Object> good = authenticator.get(options(CHALLENGE, "id.janus.org"));
        SoftwareAuthenticator thief = new SoftwareAuthenticator(ORIGIN);
        thief.create(options(CHALLENGE, "id.janus.org"));

        assertThat(verifier.verifyAuthentication(CHALLENGE, passkey, authentication(good))).isPresent();
        assertThat(Map.of(
                "the key of somebody else", thief.get(options(CHALLENGE, "id.janus.org")),
                "another challenge", authenticator.get(options(SecretTokens.generate(), "id.janus.org")),
                "another relying party", authenticator.get(options(CHALLENGE, "evil.com")),
                "another signature", with(good, "signature", "bm90IGEgc2lnbmF0dXJl"),
                "no base64", with(good, "authenticatorData", "%%%"),
                "nobody verified the user",
                authenticator.withoutUserVerification().get(options(CHALLENGE, "id.janus.org"))))
                .allSatisfy((why, credential) -> assertThat(
                        verifier.verifyAuthentication(CHALLENGE, passkey, authentication(credential)))
                        .as(why)
                        .isEmpty());
    }

    @Test
    @DisplayName("tells which challenge an answer is for")
    void challenge() {
        Map<String, Object> credential =
                new SoftwareAuthenticator(ORIGIN).create(options(CHALLENGE, "id.janus.org"));

        assertThat(verifier.challengeOf(clientDataOf(credential))).contains(CHALLENGE);
        assertThat(verifier.challengeOf("bm90IGpzb24")).isEmpty();
        assertThat(verifier.challengeOf("%%%")).isEmpty();
    }
}
